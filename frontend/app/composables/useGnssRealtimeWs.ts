import { computed, ref } from 'vue'
import type { GnssPoint } from './usePlaybackWs'
import type { GnssData } from './useICVApi'
import { GnssKalmanFilter } from '~/utils/gnssKalmanFilter'

type WsStatus = 'disconnected' | 'connecting' | 'connected' | 'error'

interface CommonResponse<T> {
    code: number
    message: string
    data: T
}

export interface LogEntry {
    time: string
    type: 'info' | 'error' | 'warn' | 'data'
    message: string
}

const MAX_TRAIL = 5000
const MAX_LOG = 100

function nowStr() {
    return new Date().toLocaleTimeString('zh-CN', { hour12: false })
}

export function useGnssRealtimeWs() {
    const config = useRuntimeConfig()

    const status = ref<WsStatus>('disconnected')
    const errorMessage = ref('')
    const gnssTrail = ref<GnssPoint[]>([])
    const lastGnssData = ref<GnssData | null>(null)
    const messageCount = ref(0)
    const lastReceivedAt = ref(0)
    const eventLog = ref<LogEntry[]>([])

    const currentPoint = computed(() =>
        gnssTrail.value.length > 0 ? gnssTrail.value[gnssTrail.value.length - 1]! : null,
    )

    let socket: WebSocket | null = null
    let reconnectTimer: ReturnType<typeof setTimeout> | null = null
    let reconnectAttempts = 0
    let manualClose = false
    let kalman: GnssKalmanFilter | null = null

    let lastLogTopic = ''

    function addLog(type: LogEntry['type'], message: string) {
        eventLog.value = [{ time: nowStr(), type, message }, ...eventLog.value].slice(0, MAX_LOG)
    }

    function toGnssPoint(data: GnssData): GnssPoint {
        return {
            latitude: data.latitude,
            longitude: data.longitude,
            altitude: data.altitude ?? 0,
            heading: data.heading ?? 0,
            speed: data.v ?? 0,
        }
    }

    const normalizeBase = (baseURL: string) => baseURL.endsWith('/') ? baseURL.slice(0, -1) : baseURL

    function buildWsUrl() {
        const rawBase = (config.public.wsBase as string) || 'http://localhost:8100'
        const baseURL = normalizeBase(rawBase)

        if (baseURL.startsWith('http://') || baseURL.startsWith('https://')) {
            const wsBase = baseURL.replace(/^http/, 'ws')
            return `${wsBase}/ws/gnss/realtime`
        }

        const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
        const wsBase = `${wsProtocol}//${window.location.host}${baseURL.startsWith('/') ? '' : '/'}${baseURL}`
        return `${wsBase}/ws/gnss/realtime`
    }

    function clearReconnectTimer() {
        if (reconnectTimer) {
            clearTimeout(reconnectTimer)
            reconnectTimer = null
        }
    }

    function scheduleReconnect() {
        clearReconnectTimer()
        reconnectAttempts += 1
        const delay = Math.min(10_000, 1000 * (2 ** Math.min(reconnectAttempts, 4)))
        addLog('warn', `${delay / 1000}s 后尝试第 ${reconnectAttempts} 次重连`)
        reconnectTimer = setTimeout(() => connect(), delay)
    }

    function connect() {
        if (socket && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING))
            return

        manualClose = false
        status.value = 'connecting'
        errorMessage.value = ''
        if (!kalman) kalman = new GnssKalmanFilter()

        const wsUrl = buildWsUrl()
        addLog('info', `正在连接 ${wsUrl}`)
        socket = new WebSocket(wsUrl)

        socket.onopen = () => {
            status.value = 'connected'
            reconnectAttempts = 0
            errorMessage.value = ''
            addLog('info', 'WebSocket 连接已建立')
        }

        socket.onmessage = (event) => {
            try {
                const payload = JSON.parse(event.data) as CommonResponse<{ topic: string, data: GnssData }>
                if (payload.code !== 200 || !payload.data) return

                const { topic, data } = payload.data
                lastGnssData.value = data
                messageCount.value += 1
                lastReceivedAt.value = Date.now()

                if (topic && topic !== lastLogTopic) {
                    addLog('info', `MQTT channel: ${topic}`)
                    lastLogTopic = topic
                }

                const spd = data.v != null ? (data.v * 3.6).toFixed(1) : '?'
                addLog('data', `[${topic ?? 'mqtt'}] lat=${data.latitude?.toFixed(6)} lng=${data.longitude?.toFixed(6)} spd=${spd}km/h hdg=${data.heading?.toFixed(1)}° sat=${data.nsv1}/${data.nsv2}`)

                const raw = toGnssPoint(data)
                const filtered = kalman!.filter(raw)
                gnssTrail.value = [...gnssTrail.value, filtered].slice(-MAX_TRAIL)
            }
            catch {
                // ignore invalid payload
            }
        }

        socket.onerror = () => {
            status.value = 'error'
            errorMessage.value = 'WebSocket 连接异常'
            addLog('error', 'WebSocket 连接异常')
        }

        socket.onclose = () => {
            socket = null
            if (manualClose) {
                status.value = 'disconnected'
                addLog('info', '连接已手动关闭')
                return
            }
            status.value = 'error'
            errorMessage.value = 'WebSocket 已断开，正在尝试重连'
            addLog('warn', 'WebSocket 已断开')
            scheduleReconnect()
        }
    }

    function disconnect() {
        manualClose = true
        clearReconnectTimer()
        if (socket) {
            socket.close()
            socket = null
        }
        status.value = 'disconnected'
    }

    function clearTrail() {
        gnssTrail.value = []
        kalman = new GnssKalmanFilter()
        messageCount.value = 0
        lastGnssData.value = null
        lastReceivedAt.value = 0
    }

    return {
        status,
        errorMessage,
        gnssTrail,
        currentPoint,
        lastGnssData,
        messageCount,
        lastReceivedAt,
        eventLog,
        connect,
        disconnect,
        clearTrail,
    }
}
