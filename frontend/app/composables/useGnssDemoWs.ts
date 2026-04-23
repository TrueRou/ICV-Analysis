import { ref } from 'vue'

type WsStatus = 'disconnected' | 'connecting' | 'connected' | 'error'

interface CommonResponse<T> {
    code: number
    message: string
    data: T
}

export interface GnssDemoMessage {
    sequence: number
    timestamp: string
    latitude: number
    longitude: number
    altitude: number
    heading: number
    speedMps: number
    source: string
}

export function useGnssDemoWs() {
    const config = useRuntimeConfig()

    const status = ref<WsStatus>('disconnected')
    const messages = ref<GnssDemoMessage[]>([])
    const errorMessage = ref('')

    let socket: WebSocket | null = null
    let reconnectTimer: ReturnType<typeof setTimeout> | null = null
    let reconnectAttempts = 0
    let manualClose = false

    const MAX_MESSAGES = 30

    const normalizeBase = (baseURL: string) => baseURL.endsWith('/') ? baseURL.slice(0, -1) : baseURL

    const buildWsUrl = () => {
        const rawBase = (config.public.wsBase as string) || 'http://localhost:8100'
        const baseURL = normalizeBase(rawBase)

        if (baseURL.startsWith('http://') || baseURL.startsWith('https://')) {
            const wsBase = baseURL.replace(/^http/, 'ws')
            return `${wsBase}/ws/gnss/demo`
        }

        const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
        const wsBase = `${wsProtocol}//${window.location.host}${baseURL.startsWith('/') ? '' : '/'}${baseURL}`
        return `${wsBase}/ws/gnss/demo`
    }

    const clearReconnectTimer = () => {
        if (reconnectTimer) {
            clearTimeout(reconnectTimer)
            reconnectTimer = null
        }
    }

    function scheduleReconnect() {
        clearReconnectTimer()
        reconnectAttempts += 1

        const delay = Math.min(10_000, 1000 * (2 ** Math.min(reconnectAttempts, 4)))
        reconnectTimer = setTimeout(() => {
            connect()
        }, delay)
    }

    function connect() {
        if (socket && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING)) {
            return
        }

        manualClose = false
        status.value = 'connecting'
        errorMessage.value = ''

        const wsUrl = buildWsUrl()
        socket = new WebSocket(wsUrl)

        socket.onopen = () => {
            status.value = 'connected'
            reconnectAttempts = 0
            errorMessage.value = ''
        }

        socket.onmessage = (event) => {
            try {
                const payload = JSON.parse(event.data) as CommonResponse<GnssDemoMessage>
                if (payload.code !== 200 || !payload.data) {
                    return
                }

                messages.value = [payload.data, ...messages.value].slice(0, MAX_MESSAGES)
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

    return {
        status,
        messages,
        errorMessage,
        connect,
        disconnect,
    }
}
