import { reactive, ref } from 'vue'
import { GnssKalmanFilter } from '~/utils/gnssKalmanFilter'

type WsStatus = 'disconnected' | 'connecting' | 'connected' | 'error'

interface CommonResponse<T> {
    code: number
    message: string
    data: T
}

export interface GnssPoint {
    latitude: number
    longitude: number
    altitude: number
    heading: number
    speed: number
}

export interface PlaybackFrameMessage {
    frameSeq: number
    frameIndex: number
    totalFrames: number
    timestamp: number
    gnss: GnssPoint | null
    state: 'playing' | 'paused' | 'finished' | 'error'
}

export interface PlaybackReadyInfo {
    totalFrames: number
    gnssCount: number
    hasGnss: boolean
    durationMs: number
    cameraId: string
    mainPosition: string
}

interface PlaybackCommand {
    action: 'start' | 'startByTimeRange' | 'pause' | 'resume' | 'stop' | 'seek' | 'switchCamera' | 'switchVariant'
    videoId?: number
    fps?: number
    seekFrame?: number
    gnssStartTime?: string
    position?: string
    variant?: string
    startTime?: string
    endTime?: string
}

const PACKET_MAGIC = 0x50424B32 // PBK2
const FIXED_POSITIONS = ['正前', '左前', '右前', '左后', '右后', '正后'] as const
type FixedPosition = typeof FIXED_POSITIONS[number]
const SURROUND_FRAME_MIN_INTERVAL_MS = 100

function createEmptySurroundBuffers(): Record<FixedPosition, ArrayBuffer | null> {
    return {
        正前: null,
        左前: null,
        右前: null,
        左后: null,
        右后: null,
        正后: null,
    }
}

export function usePlaybackWs() {
    const config = useRuntimeConfig()

    const status = ref<WsStatus>('disconnected')
    const currentFrame = ref<PlaybackFrameMessage | null>(null)
    const currentFrameBuffer = ref<ArrayBuffer | null>(null)
    const surroundFrameBuffers = reactive<Record<FixedPosition, ArrayBuffer | null>>(createEmptySurroundBuffers())
    const gnssTrail = ref<GnssPoint[]>([])
    const errorMessage = ref('')
    const playbackInfo = ref<PlaybackReadyInfo | null>(null)
    const mainPosition = ref<string>('正前')
    const currentVariant = ref<string>('main')

    let socket: WebSocket | null = null
    let reconnectTimer: ReturnType<typeof setTimeout> | null = null
    let reconnectAttempts = 0
    let manualClose = false
    let latestPendingPacket: ArrayBuffer | null = null
    let isParsingPacket = false
    let lastSurroundFrameAt = 0
    const kalmanFilter = new GnssKalmanFilter()

    const decoder = new TextDecoder('utf-8')

    const normalizeBase = (baseURL: string) => baseURL.endsWith('/') ? baseURL.slice(0, -1) : baseURL

    const buildWsUrl = () => {
        const rawBase = (config.public.wsBase as string) || 'http://localhost:8100'
        const baseURL = normalizeBase(rawBase)

        if (baseURL.startsWith('http://') || baseURL.startsWith('https://')) {
            const wsBase = baseURL.replace(/^http/, 'ws')
            return `${wsBase}/ws/video/playback`
        }

        const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
        const wsBase = `${wsProtocol}//${window.location.host}${baseURL.startsWith('/') ? '' : '/'}${baseURL}`
        return `${wsBase}/ws/video/playback`
    }

    const clearReconnectTimer = () => {
        if (reconnectTimer) {
            clearTimeout(reconnectTimer)
            reconnectTimer = null
        }
    }

    const resetSurroundBuffers = () => {
        for (const position of FIXED_POSITIONS) {
            surroundFrameBuffers[position] = null
        }
    }

    const parseAggregatedPacket = (buffer: ArrayBuffer) => {
        const baseHeaderBytes = 16
        if (buffer.byteLength < baseHeaderBytes)
            return

        const view = new DataView(buffer)
        const magic = view.getInt32(0, false)
        if (magic !== PACKET_MAGIC)
            return

        const jsonLength = view.getInt32(4, false)
        const imageCount = view.getInt32(8, false)
        const frameSeq = view.getInt32(12, false)

        if (jsonLength < 0 || imageCount <= 0)
            return

        const lengthTableStart = 16
        const lengthTableBytes = imageCount * 4
        const jsonStart = lengthTableStart + lengthTableBytes
        const jsonEnd = jsonStart + jsonLength

        if (jsonEnd > buffer.byteLength)
            return

        const imageLengths: number[] = []
        for (let i = 0; i < imageCount; i += 1) {
            const len = view.getInt32(lengthTableStart + i * 4, false)
            imageLengths.push(Math.max(0, len))
        }

        let metadata: PlaybackFrameMessage
        try {
            const jsonText = decoder.decode(buffer.slice(jsonStart, jsonEnd))
            metadata = JSON.parse(jsonText) as PlaybackFrameMessage
        }
        catch {
            return
        }

        if (metadata.frameSeq === undefined || metadata.frameSeq === null) {
            metadata.frameSeq = frameSeq
        }

        currentFrame.value = metadata
        if (metadata.gnss) {
            const filtered = kalmanFilter.filter(metadata.gnss)
            metadata.gnss = filtered
            gnssTrail.value.push(filtered)
        }

        const now = Date.now()
        const canUpdateSurround = (now - lastSurroundFrameAt) >= SURROUND_FRAME_MIN_INTERVAL_MS

        let imageOffset = jsonEnd
        for (let slot = 0; slot < imageLengths.length; slot += 1) {
            const imgLen = imageLengths[slot] ?? 0
            const nextOffset = imageOffset + imgLen
            if (nextOffset > buffer.byteLength)
                break

            if (imgLen > 0) {
                const slice = buffer.slice(imageOffset, nextOffset)
                if (slot === 0) {
                    currentFrameBuffer.value = slice
                }
                else {
                    const position = FIXED_POSITIONS[slot - 1]
                    if (position && canUpdateSurround) {
                        surroundFrameBuffers[position] = slice
                    }
                }
            }
            imageOffset = nextOffset
        }

        if (canUpdateSurround) {
            lastSurroundFrameAt = now
        }
    }

    const processLatestPacket = () => {
        while (latestPendingPacket) {
            const packet = latestPendingPacket
            latestPendingPacket = null
            parseAggregatedPacket(packet)
        }
        isParsingPacket = false
    }

    const enqueuePacket = (buffer: ArrayBuffer) => {
        latestPendingPacket = buffer
        if (isParsingPacket)
            return
        isParsingPacket = true
        queueMicrotask(processLatestPacket)
    }

    const scheduleReconnect = () => {
        clearReconnectTimer()
        reconnectAttempts += 1
        const delay = Math.min(10_000, 1000 * (2 ** Math.min(reconnectAttempts, 4)))
        reconnectTimer = setTimeout(() => connect(), delay)
    }

    function connect() {
        if (socket && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING)) {
            return
        }

        manualClose = false
        status.value = 'connecting'
        errorMessage.value = ''

        socket = new WebSocket(buildWsUrl())
        socket.binaryType = 'arraybuffer'

        socket.onopen = () => {
            status.value = 'connected'
            reconnectAttempts = 0
            errorMessage.value = ''
        }

        socket.onmessage = (event) => {
            if (event.data instanceof ArrayBuffer) {
                enqueuePacket(event.data)
                return
            }

            if (event.data instanceof Blob) {
                void event.data.arrayBuffer().then((buffer) => {
                    enqueuePacket(buffer)
                })
                return
            }

            try {
                const payload = JSON.parse(event.data) as CommonResponse<any>
                if (payload.code !== 200 || !payload.data) {
                    if (payload.message)
                        errorMessage.value = payload.message
                    return
                }

                // "ready" message carries playback metadata, not a frame
                if (payload.message === 'ready') {
                    playbackInfo.value = payload.data as PlaybackReadyInfo
                    if (playbackInfo.value.mainPosition) {
                        mainPosition.value = playbackInfo.value.mainPosition
                    }
                }
            }
            catch {
                // ignore invalid payload
            }
        }

        socket.onerror = () => {
            status.value = 'error'
            errorMessage.value = 'WebSocket 连接异常'
        }

        socket.onclose = () => {
            socket = null
            if (manualClose) {
                status.value = 'disconnected'
                return
            }
            status.value = 'error'
            errorMessage.value = 'WebSocket 已断开，正在尝试重连'
            scheduleReconnect()
        }
    }

    const disconnect = () => {
        manualClose = true
        clearReconnectTimer()
        if (socket) {
            socket.close()
            socket = null
        }
        status.value = 'disconnected'
    }

    const sendCommand = (cmd: PlaybackCommand) => {
        if (socket && socket.readyState === WebSocket.OPEN) {
            socket.send(JSON.stringify(cmd))
        }
    }

    const startPlayback = (videoId: number, fps = 10, gnssStartTime?: string) => {
        gnssTrail.value = []
        kalmanFilter.reset()
        currentFrame.value = null
        currentFrameBuffer.value = null
        resetSurroundBuffers()
        playbackInfo.value = null
        currentVariant.value = 'main'
        sendCommand({ action: 'start', videoId, fps, gnssStartTime })
    }

    const startByTimeRange = (startTime: string, endTime: string, fps = 10) => {
        gnssTrail.value = []
        kalmanFilter.reset()
        currentFrame.value = null
        currentFrameBuffer.value = null
        resetSurroundBuffers()
        playbackInfo.value = null
        currentVariant.value = 'main'
        sendCommand({ action: 'startByTimeRange', startTime, endTime, fps })
    }

    const pause = () => sendCommand({ action: 'pause' })
    const resume = () => sendCommand({ action: 'resume' })
    const stop = () => sendCommand({ action: 'stop' })
    const seek = (frameIndex: number) => {
        gnssTrail.value = []
        kalmanFilter.reset()
        sendCommand({ action: 'seek', seekFrame: frameIndex })
    }
    const switchCamera = (position: string) => {
        mainPosition.value = position
        sendCommand({ action: 'switchCamera', position })
    }
    const switchVariant = (variant: string) => {
        currentVariant.value = variant
        sendCommand({ action: 'switchVariant', variant })
    }

    return {
        status,
        currentFrame,
        currentFrameBuffer,
        surroundFrameBuffers,
        gnssTrail,
        errorMessage,
        playbackInfo,
        mainPosition,
        currentVariant,
        connect,
        disconnect,
        sendCommand,
        startPlayback,
        startByTimeRange,
        pause,
        resume,
        stop,
        seek,
        switchCamera,
        switchVariant,
    }
}
