import { ref } from 'vue'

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
}

interface PlaybackCommand {
  action: 'start' | 'pause' | 'resume' | 'stop' | 'seek'
  videoId?: number
  fps?: number
  seekFrame?: number
  gnssStartTime?: string
}

export const usePlaybackWs = () => {
  const config = useRuntimeConfig()

  const status = ref<WsStatus>('disconnected')
  const currentFrame = ref<PlaybackFrameMessage | null>(null)
  const currentFrameBuffer = ref<ArrayBuffer | null>(null)
  const gnssTrail = ref<GnssPoint[]>([])
  const errorMessage = ref('')
  const playbackInfo = ref<PlaybackReadyInfo | null>(null)

  let socket: WebSocket | null = null
  let reconnectTimer: ReturnType<typeof setTimeout> | null = null
  let reconnectAttempts = 0
  let manualClose = false
  let pendingMeta: PlaybackFrameMessage | null = null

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

  const scheduleReconnect = () => {
    clearReconnectTimer()
    reconnectAttempts += 1
    const delay = Math.min(10_000, 1000 * (2 ** Math.min(reconnectAttempts, 4)))
    reconnectTimer = setTimeout(() => connect(), delay)
  }

  const connect = () => {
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
      // binary message = image data, pair with pending metadata
      if (event.data instanceof ArrayBuffer) {
        currentFrameBuffer.value = event.data

        if (pendingMeta) {
          currentFrame.value = pendingMeta
          if (pendingMeta.gnss) {
            gnssTrail.value = [...gnssTrail.value, pendingMeta.gnss]
          }
          pendingMeta = null
        }
        return
      }

      if (event.data instanceof Blob) {
        void event.data.arrayBuffer().then((buffer) => {
          currentFrameBuffer.value = buffer

          if (pendingMeta) {
            currentFrame.value = pendingMeta
            if (pendingMeta.gnss) {
              gnssTrail.value = [...gnssTrail.value, pendingMeta.gnss]
            }
            pendingMeta = null
          }
        })
        return
      }

      // text message = JSON metadata
      try {
        const payload = JSON.parse(event.data) as CommonResponse<any>
        if (payload.code !== 200 || !payload.data) {
          if (payload.message) errorMessage.value = payload.message
          return
        }

        // "ready" message carries playback metadata, not a frame
        if (payload.message === 'ready') {
          playbackInfo.value = payload.data as PlaybackReadyInfo
          return
        }

        // store as pending, will be applied when binary arrives
        pendingMeta = payload.data as PlaybackFrameMessage

        // for non-image states (finished/error), apply immediately
        if (payload.data.state === 'finished' || payload.data.state === 'error') {
          currentFrame.value = payload.data
          if (payload.data.gnss) {
            gnssTrail.value = [...gnssTrail.value, payload.data.gnss]
          }
          pendingMeta = null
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
    currentFrame.value = null
    currentFrameBuffer.value = null
    playbackInfo.value = null
    pendingMeta = null
    sendCommand({ action: 'start', videoId, fps, gnssStartTime })
  }

  const pause = () => sendCommand({ action: 'pause' })
  const resume = () => sendCommand({ action: 'resume' })
  const stop = () => sendCommand({ action: 'stop' })
  const seek = (frameIndex: number) => sendCommand({ action: 'seek', seekFrame: frameIndex })

  return {
    status,
    currentFrame,
    currentFrameBuffer,
    gnssTrail,
    errorMessage,
    playbackInfo,
    connect,
    disconnect,
    sendCommand,
    startPlayback,
    pause,
    resume,
    stop,
    seek,
  }
}
