import { ref, reactive } from 'vue'

type WsStatus = 'disconnected' | 'connecting' | 'connected' | 'error'

interface CommonResponse<T> {
  code: number
  message: string
  data: T
}

export interface SurroundCameraInfo {
  position: string
  cameraId: string
  totalFrames: number
}

export interface SurroundReadyInfo {
  cameras: SurroundCameraInfo[]
  durationMs: number
}

interface SurroundFrameMessage {
  position: string
  frameIndex: number
  totalFrames: number
  timestamp: number
  state: 'playing' | 'paused' | 'finished' | 'error'
}

interface SurroundCommand {
  action: 'start' | 'pause' | 'resume' | 'stop'
  videoId?: number
}

export const useSurroundWs = () => {
  const config = useRuntimeConfig()

  const status = ref<WsStatus>('disconnected')
  const cameras = ref<SurroundCameraInfo[]>([])
  const frameBuffers = reactive<Record<string, ArrayBuffer | null>>({})
  const errorMessage = ref('')
  const playbackState = ref<'idle' | 'playing' | 'paused' | 'finished'>('idle')

  let socket: WebSocket | null = null
  let reconnectTimer: ReturnType<typeof setTimeout> | null = null
  let reconnectAttempts = 0
  let manualClose = false
  let pendingPosition: string | null = null

  const normalizeBase = (baseURL: string) => baseURL.endsWith('/') ? baseURL.slice(0, -1) : baseURL

  const buildWsUrl = () => {
    const rawBase = (config.public.wsBase as string) || 'http://localhost:8100'
    const baseURL = normalizeBase(rawBase)
    if (baseURL.startsWith('http://') || baseURL.startsWith('https://')) {
      return `${baseURL.replace(/^http/, 'ws')}/ws/video/surround`
    }
    const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
    return `${wsProtocol}//${window.location.host}${baseURL.startsWith('/') ? '' : '/'}${baseURL}/ws/video/surround`
  }

  const clearReconnectTimer = () => {
    if (reconnectTimer) { clearTimeout(reconnectTimer); reconnectTimer = null }
  }

  const scheduleReconnect = () => {
    clearReconnectTimer()
    reconnectAttempts += 1
    const delay = Math.min(10_000, 1000 * (2 ** Math.min(reconnectAttempts, 4)))
    reconnectTimer = setTimeout(() => connect(), delay)
  }

  const connect = () => {
    if (socket && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING)) return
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
        if (pendingPosition) {
          frameBuffers[pendingPosition] = event.data
          pendingPosition = null
        }
        return
      }

      try {
        const payload = JSON.parse(event.data) as CommonResponse<any>
        if (payload.code !== 200 || !payload.data) {
          if (payload.message) errorMessage.value = payload.message
          return
        }

        if (payload.message === 'ready') {
          const info = payload.data as SurroundReadyInfo
          cameras.value = info.cameras
          for (const cam of info.cameras) {
            frameBuffers[cam.position] = null
          }
          return
        }

        const frame = payload.data as SurroundFrameMessage
        pendingPosition = frame.position
        playbackState.value = frame.state === 'finished' ? 'finished'
          : frame.state === 'paused' ? 'paused' : 'playing'
      } catch { /* ignore */ }
    }

    socket.onerror = () => {
      status.value = 'error'
      errorMessage.value = 'WebSocket 连接异常'
    }

    socket.onclose = () => {
      socket = null
      if (manualClose) { status.value = 'disconnected'; return }
      status.value = 'error'
      errorMessage.value = '环视 WebSocket 已断开，正在重连'
      scheduleReconnect()
    }
  }

  const disconnect = () => {
    manualClose = true
    clearReconnectTimer()
    if (socket) { socket.close(); socket = null }
    status.value = 'disconnected'
    playbackState.value = 'idle'
  }

  const sendCommand = (cmd: SurroundCommand) => {
    if (socket && socket.readyState === WebSocket.OPEN) {
      socket.send(JSON.stringify(cmd))
    }
  }

  const start = (videoId: number) => {
    cameras.value = []
    Object.keys(frameBuffers).forEach(k => { frameBuffers[k] = null })
    playbackState.value = 'idle'
    pendingPosition = null
    sendCommand({ action: 'start', videoId })
  }

  const pause = () => sendCommand({ action: 'pause' })
  const resume = () => sendCommand({ action: 'resume' })
  const stop = () => {
    sendCommand({ action: 'stop' })
    playbackState.value = 'idle'
  }

  return {
    status,
    cameras,
    frameBuffers,
    errorMessage,
    playbackState,
    connect,
    disconnect,
    start,
    pause,
    resume,
    stop,
  }
}
