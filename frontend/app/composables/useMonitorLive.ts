import type { MonitorMode, TrackPoint, VideoPlaybackState } from '../types/monitor'
import type { GnssData, VideoTimeSlot } from './useICVApi'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useAuth } from './useAuth'
import { useICVApi } from './useICVApi'
import { usePlaybackWs } from './usePlaybackWs'

function normalizeTimestamp(value?: string) {
    if (!value) {
        return new Date().toISOString()
    }

    const normalized = value.includes('T') ? value : value.replace(' ', 'T')
    return normalized.includes('+') || normalized.endsWith('Z') ? normalized : `${normalized}+08:00`
}

function formatQueryDate(value: string) {
    return normalizeTimestamp(value)
}

function resolveGnssQuality(status?: number) {
    const statusLevel = Math.floor((status ?? 0) / 16)
    if ([4, 8].includes(statusLevel)) {
        return 'RTK Fix' as const
    }
    if ([5, 9, 2, 7].includes(statusLevel)) {
        return 'RTK Float' as const
    }
    return 'GPS' as const
}

function resolveVehicleStatus(speedKmh: number) {
    // Speed thresholds in km/h
    if (speedKmh <= 2) {
        return '停车校验' as const
    }
    if (speedKmh <= 8) {
        return '减速观察' as const
    }
    return '巡航中' as const
}

function toTrackPoint(source: GnssData, _index: number): TrackPoint | null {
    if (typeof source.latitude !== 'number' || typeof source.longitude !== 'number') {
        return null
    }
    // Convert m/s to km/h: multiply by 3.6
    const speedMs = Number(source.v ?? 0)
    const speedKmh = speedMs * 3.6
    const timestamp = normalizeTimestamp(source.timestamp)

    return {
        id: `gnss-${source.id}`,
        timestamp,
        lng: source.longitude,
        lat: source.latitude,
        heading: Number(source.heading ?? 0),
        speed: Math.round(speedKmh),
        status: resolveVehicleStatus(speedKmh),
        gnssQuality: resolveGnssQuality(source.status),
        note: `来源于 GNSS 实时数据，海拔 ${Math.round(Number(source.altitude ?? 0))} m，卫星数 ${source.nsv1 ?? 0}/${source.nsv2 ?? 0}。`,
    }
}

function formatClock(timestamp: string) {
    return new Intl.DateTimeFormat('zh-CN', {
        hour: '2-digit',
        minute: '2-digit',
        second: '2-digit',
        hour12: false,
    }).format(new Date(timestamp))
}

function sortTrackPointsByTimestamp(points: TrackPoint[]): TrackPoint[] {
    return points
        .map(point => ({ point, ts: Date.parse(point.timestamp) }))
        .sort((a, b) => a.ts - b.ts)
        .map(item => item.point)
}

interface VideoFile {
    id: number
    fileName: string
    fileSize: number
    uploadTime: string
}

export function useMonitorLive(_initialMode: MonitorMode = 'playback') {
    const api = useICVApi()
    const auth = useAuth()
    const playbackWs = usePlaybackWs()

    const mode = ref<MonitorMode>('playback')
    const allPoints = ref<TrackPoint[]>([])
    const displayedTrack = ref<TrackPoint[]>([])
    const playbackStart = ref(0)
    const playbackEnd = ref(0)
    const playbackIndex = ref(0)
    const playbackSpeed = ref(1)
    const isPlaying = ref(false)
    const loading = ref(false)
    const errorMessage = ref('')
    const backendConnected = ref(false)

    const username = ref('test')
    const password = ref('12345678')
    const authLoading = ref(false)
    const authError = ref('')
    const lidarScanCount = ref<number | null>(null)
    const mwScanCount = ref<number | null>(null)

    // Video playback state
    const videoFiles = ref<VideoFile[]>([])
    const frontVideoFiles = computed(() =>
        videoFiles.value.filter(f => f.fileName.includes('_正前_')),
    )
    const selectedVideoId = ref<number | null>(null)
    const videosLoading = ref(false)
    const showVideo = ref(true)
    const showGnssSelector = ref(false)
    const gnssTimestamps = ref<string[]>([])
    const selectedGnssStartTime = ref<string | null>(null)
    const gnssTimestampsLoading = ref(false)
    const currentTrackPointIndex = ref(0)

    // Time-range playback state
    const playbackMode = ref<'byFile' | 'byTimeRange'>('byFile')
    const availableDates = ref<string[]>([])
    const selectedDate = ref<string | null>(null)
    const timeSlots = ref<VideoTimeSlot[]>([])
    const selectedTimeSlot = ref<VideoTimeSlot | null>(null)
    const datesLoading = ref(false)
    const timeSlotsLoading = ref(false)

    let playbackTimer: ReturnType<typeof setInterval> | null = null
    let playbackRangeRefreshTimer: ReturnType<typeof setTimeout> | null = null

    const playbackSpeedOptions = [
        { label: '0.5x', value: 0.5 },
        { label: '1x', value: 1 },
        { label: '2x', value: 2 },
        { label: '4x', value: 4 },
    ]

    const currentPoint = computed((): TrackPoint | null => {
        if (!displayedTrack.value.length) {
            return null
        }
        return displayedTrack.value[Math.min(playbackIndex.value, displayedTrack.value.length - 1)] ?? null
    })

    const selectedPoint = computed((): TrackPoint | null => currentPoint.value)

    const timelineOptions = computed(() =>
        displayedTrack.value.map((point, index) => ({
            index,
            label: formatClock(point.timestamp),
        })),
    )

    // Video playback derived state
    const videoPlaybackState = computed((): VideoPlaybackState => {
        if (playbackWs.status.value === 'disconnected')
            return 'idle'
        if (playbackWs.status.value === 'connecting')
            return 'connecting'
        if (playbackWs.status.value === 'error')
            return 'error'
        if (playbackWs.currentFrame.value?.state === 'playing')
            return 'playing'
        if (playbackWs.currentFrame.value?.state === 'paused')
            return 'paused'
        if (playbackWs.currentFrame.value?.state === 'finished')
            return 'finished'
        return 'idle'
    })

    const videoPlaybackStateLabel = computed(() => {
        const labels: Record<VideoPlaybackState, string> = {
            idle: '待机',
            connecting: '连接中',
            playing: '播放中',
            paused: '已暂停',
            finished: '已结束',
            error: '连接异常',
        }
        return labels[videoPlaybackState.value]
    })

    const videoFrameProgress = computed(() => {
        const frame = playbackWs.currentFrame.value
        if (!frame)
            return ''
        return `${frame.frameIndex + 1} / ${frame.totalFrames}`
    })

    const currentVideoGnssPoint = computed(() => playbackWs.currentFrame.value?.gnss ?? null)
    const currentVideoTrackPoint = computed((): TrackPoint | null => {
        if (!displayedTrack.value.length) {
            return null
        }
        return displayedTrack.value[Math.min(currentTrackPointIndex.value, displayedTrack.value.length - 1)] ?? null
    })

    const stats = computed(() => {
        return [
            { label: '车辆速度', value: currentVideoGnssPoint.value ? `${(currentVideoGnssPoint.value.speed * 3.6).toFixed(2)} km/h` : '--' },
            { label: '航向角', value: currentVideoGnssPoint.value ? `${currentVideoGnssPoint.value.heading}` : '--' },
            { label: '视频状态', value: videoPlaybackStateLabel.value },
            { label: '视频帧', value: videoFrameProgress.value || '--' },
        ]
    })

    const playbackProgress = computed(() => {
        if (playbackEnd.value <= playbackStart.value) {
            return 0
        }
        return Math.round(((playbackIndex.value - playbackStart.value) / (playbackEnd.value - playbackStart.value)) * 100)
    })

    const sourceSummary = computed(() => [
        { label: '激光雷达数据', value: lidarScanCount.value == null ? '未查询' : `${lidarScanCount.value} 条` },
        { label: '毫米波雷达数据', value: mwScanCount.value == null ? '未查询' : `${mwScanCount.value} 条` },
    ])

    async function loadSourceSummary() {
        try {
            const [laser, mw] = await Promise.allSettled([
                api.listLidarScans({ page: 1, pageSize: 5 }),
                api.listMillimeterWaveScans({ page: 1, pageSize: 5 }),
            ])

            if (laser.status === 'fulfilled') {
                lidarScanCount.value = laser.value.total
            }

            if (mw.status === 'fulfilled') {
                mwScanCount.value = mw.value.total
            }
        }
        catch {
            // Ignore source summary failures
        }
    }

    async function loadVideoFiles() {
        videosLoading.value = true
        try {
            const resp = await fetch(`/api/video/files`)
            const json = await resp.json()
            if (json.success && Array.isArray(json.data)) {
                videoFiles.value = json.data
            }
        }
        catch {
            // Video file list may not be available
        }
        finally {
            videosLoading.value = false
        }
    }

    function applyTrack(points: TrackPoint[]) {
        allPoints.value = points
        displayedTrack.value = points
        playbackStart.value = 0
        playbackEnd.value = Math.max(points.length - 1, 0)
        playbackIndex.value = 0
    }

    async function loadAllGnssData() {
        loading.value = true
        errorMessage.value = ''

        try {
            const gnssData = await api.listAllGnssData()
            const points = gnssData
                .map(toTrackPoint)
                .filter((point): point is TrackPoint => point !== null)

            const sortedPoints = sortTrackPointsByTimestamp(points)

            if (!sortedPoints.length) {
                throw new Error('GNSS 接口已连接，但当前没有可展示的数据。')
            }

            applyTrack(sortedPoints)
            backendConnected.value = true
            await loadSourceSummary()
        }
        catch (error) {
            backendConnected.value = false
            errorMessage.value = error instanceof Error ? error.message : '加载 GNSS 数据失败。'
        }
        finally {
            loading.value = false
        }
    }

    async function refreshPlaybackRange() {
        if (!allPoints.value.length) {
            return
        }

        const startPoint = allPoints.value[Math.min(playbackStart.value, allPoints.value.length - 1)]
        const endPoint = allPoints.value[Math.min(playbackEnd.value, allPoints.value.length - 1)]

        if (!startPoint || !endPoint) {
            return
        }

        try {
            const gnssData = await api.listGnssDataByTimeRange(
                formatQueryDate(startPoint.timestamp),
                formatQueryDate(endPoint.timestamp),
            )

            const points = gnssData
                .map(toTrackPoint)
                .filter((point): point is TrackPoint => point !== null)
            const sortedPoints = sortTrackPointsByTimestamp(points)

            displayedTrack.value = sortedPoints.length ? sortedPoints : allPoints.value.slice(playbackStart.value, playbackEnd.value + 1)
            playbackIndex.value = 0
        }
        catch {
            displayedTrack.value = allPoints.value.slice(playbackStart.value, playbackEnd.value + 1)
            playbackIndex.value = 0
        }
    }

    // Video playback controls
    function startVideoPlayback(videoId: number, gnssStartTime?: string) {
        currentTrackPointIndex.value = 0
        if (!allPoints.value.length) {
            loadAllGnssData()
        }
        playbackWs.connect()
        const waitAndStart = setInterval(() => {
            if (playbackWs.status.value === 'connected') {
                clearInterval(waitAndStart)
                playbackWs.startPlayback(videoId, 10, gnssStartTime)
            }
        }, 100)
        setTimeout(() => clearInterval(waitAndStart), 5000)
    }

    function stopVideoPlayback() {
        currentTrackPointIndex.value = 0
        playbackWs.stop()
        playbackWs.disconnect()
    }

    function toggleVideoPause() {
        if (playbackWs.currentFrame.value?.state === 'paused') {
            playbackWs.resume()
        }
        else {
            playbackWs.pause()
        }
    }

    let seekDebounceTimer: ReturnType<typeof setTimeout> | null = null

    function seekVideoFrame(index: number) {
        if (seekDebounceTimer === null) {
            playbackWs.gnssTrail.value = []
        }
        if (seekDebounceTimer) {
            clearTimeout(seekDebounceTimer)
        }
        seekDebounceTimer = setTimeout(() => {
            seekDebounceTimer = null
            playbackWs.seek(index)
        }, 80)
    }

    function confirmGnssStartTime() {
        if (!selectedVideoId.value || !selectedGnssStartTime.value)
            return
        showGnssSelector.value = false
        startVideoPlayback(selectedVideoId.value, selectedGnssStartTime.value)
    }

    // Time-range playback controls
    async function loadAvailableDates() {
        datesLoading.value = true
        try {
            availableDates.value = await api.listVideoDates()
        }
        catch {
            availableDates.value = []
        }
        finally {
            datesLoading.value = false
        }
    }

    async function loadTimeSlots(date: string) {
        timeSlotsLoading.value = true
        selectedTimeSlot.value = null
        try {
            timeSlots.value = await api.listVideoTimeSlots(date)
        }
        catch {
            timeSlots.value = []
        }
        finally {
            timeSlotsLoading.value = false
        }
    }

    function startTimeRangePlayback() {
        if (!selectedTimeSlot.value) return
        currentTrackPointIndex.value = 0
        if (!allPoints.value.length) {
            loadAllGnssData()
        }
        playbackWs.connect()
        const waitAndStart = setInterval(() => {
            if (playbackWs.status.value === 'connected') {
                clearInterval(waitAndStart)
                playbackWs.startByTimeRange(
                    selectedTimeSlot.value!.startTime,
                    selectedTimeSlot.value!.endTime,
                    10,
                )
            }
        }, 100)
        setTimeout(() => clearInterval(waitAndStart), 5000)
    }

    /** 判断日期是否可选（用于日期选择器的 disabled-date） */
    function isDateAvailable(date: Date): boolean {
        const dateStr = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
        return availableDates.value.includes(dateStr)
    }

    // Watch for GNSS mismatch on video playback
    watch(() => playbackWs.playbackInfo.value, async (info) => {
        if (info && !info.hasGnss) {
            showGnssSelector.value = true
            gnssTimestampsLoading.value = true
            try {
                gnssTimestamps.value = await api.listGnssTimestamps()
            }
            catch {
                gnssTimestamps.value = []
            }
            finally {
                gnssTimestampsLoading.value = false
            }
        }
        else {
            showGnssSelector.value = false
        }
    })

    // Auth
    async function login() {
        authLoading.value = true
        authError.value = ''
        try {
            await auth.login(username.value, password.value)
        }
        catch (error) {
            authError.value = error instanceof Error ? error.message : '登录失败，请检查用户名和密码。'
        }
        finally {
            authLoading.value = false
        }
    }

    function logout() {
        auth.logout()
    }

    // GNSS track playback timer
    function stopPlayback() {
        if (playbackTimer) {
            clearInterval(playbackTimer)
            playbackTimer = null
        }
        isPlaying.value = false
    }

    function startPlayback() {
        stopPlayback()
        isPlaying.value = true
        playbackTimer = setInterval(() => {
            if (playbackIndex.value >= Math.max(displayedTrack.value.length - 1, 0)) {
                stopPlayback()
                return
            }

            playbackIndex.value += 1
        }, Math.max(300, 1200 / playbackSpeed.value))
    }

    function setPlaybackRange(start: number, end: number) {
        playbackStart.value = Math.min(start, end)
        playbackEnd.value = Math.max(start, end)
    }

    function scheduleRefreshPlaybackRange() {
        if (playbackRangeRefreshTimer) {
            clearTimeout(playbackRangeRefreshTimer)
            playbackRangeRefreshTimer = null
        }

        playbackRangeRefreshTimer = setTimeout(() => {
            playbackRangeRefreshTimer = null
            void refreshPlaybackRange()
        }, 220)
    }

    function seekPlayback(nextIndex: number) {
        playbackIndex.value = Math.min(Math.max(nextIndex, 0), Math.max(displayedTrack.value.length - 1, 0))
    }

    function togglePlayback() {
        if (isPlaying.value) {
            stopPlayback()
            return
        }

        startPlayback()
    }

    function stepPlayback(step: number) {
        stopPlayback()
        seekPlayback(playbackIndex.value + step)
    }

    function setPlaybackSpeed(value: number) {
        playbackSpeed.value = value
        if (isPlaying.value) {
            startPlayback()
        }
    }

    watch(mode, async (nextMode) => {
        if (nextMode !== 'playback') {
            mode.value = 'playback'
            return
        }

        await refreshPlaybackRange()
    }, { immediate: true })

    // Switching playback mode or selecting a new video/time-slot should stop current playback
    watch(playbackMode, () => {
        stopVideoPlayback()
    })

    watch(selectedVideoId, () => {
        stopVideoPlayback()
    })

    watch(selectedTimeSlot, () => {
        stopVideoPlayback()
    })

    watch([playbackStart, playbackEnd], async () => {
        if (mode.value === 'playback') {
            scheduleRefreshPlaybackRange()
        }
    })

    watch(
        [
            () => playbackWs.currentFrame.value?.frameIndex,
            () => playbackWs.currentFrame.value?.totalFrames,
            () => displayedTrack.value.length,
        ],
        ([frameIndex, totalFrames, trackLength]) => {
            if (!trackLength || frameIndex === undefined || frameIndex === null) {
                currentTrackPointIndex.value = 0
                return
            }

            const maxTrackIndex = Math.max(trackLength - 1, 0)
            if (!totalFrames || totalFrames <= 1) {
                currentTrackPointIndex.value = 0
                return
            }

            const ratio = Math.min(Math.max(frameIndex / (totalFrames - 1), 0), 1)
            currentTrackPointIndex.value = Math.min(Math.round(ratio * maxTrackIndex), maxTrackIndex)
        },
        { immediate: true },
    )

    onMounted(async () => {
        await Promise.all([loadVideoFiles(), loadAvailableDates()])
    })

    onBeforeUnmount(() => {
        stopPlayback()
        if (playbackRangeRefreshTimer) {
            clearTimeout(playbackRangeRefreshTimer)
            playbackRangeRefreshTimer = null
        }
        if (seekDebounceTimer) {
            clearTimeout(seekDebounceTimer)
            seekDebounceTimer = null
        }
        stopVideoPlayback()
    })

    return {
        mode,
        allPoints,
        displayedTrack,
        currentPoint,
        selectedPoint,
        stats,
        timelineOptions,
        playbackStart,
        playbackEnd,
        playbackIndex,
        playbackProgress,
        playbackSpeed,
        playbackSpeedOptions,
        isPlaying,
        loading,
        errorMessage,
        backendConnected,
        username,
        password,
        authLoading,
        authError,
        currentUser: auth.user,
        currentAccess: auth.access,
        sourceSummary,

        // Video playback
        videoFiles,
        frontVideoFiles,
        selectedVideoId,
        videosLoading,
        showVideo,
        showGnssSelector,
        gnssTimestamps,
        selectedGnssStartTime,
        gnssTimestampsLoading,
        videoPlaybackState,
        videoPlaybackStateLabel,
        videoFrameProgress,
        currentTrackPointIndex,
        currentVideoTrackPoint,
        videoGnssTrail: playbackWs.gnssTrail,
        currentVideoGnssPoint,
        currentFrameBuffer: playbackWs.currentFrameBuffer,
        currentVideoFrame: playbackWs.currentFrame,
        videoPlaybackInfo: playbackWs.playbackInfo,
        wsStatus: playbackWs.status,
        wsError: playbackWs.errorMessage,

        surroundFrameBuffers: playbackWs.surroundFrameBuffers,
        mainPosition: playbackWs.mainPosition,
        currentVariant: playbackWs.currentVariant,

        // Time-range playback
        playbackMode,
        availableDates,
        selectedDate,
        timeSlots,
        selectedTimeSlot,
        datesLoading,
        timeSlotsLoading,

        // Methods
        login,
        logout,
        loadAllGnssData,
        setPlaybackRange,
        seekPlayback,
        togglePlayback,
        stepPlayback,
        setPlaybackSpeed,
        formatClock,
        startVideoPlayback,
        stopVideoPlayback,
        toggleVideoPause,
        seekVideoFrame,
        switchCamera: playbackWs.switchCamera,
        switchVariant: playbackWs.switchVariant,
        confirmGnssStartTime,
        loadAvailableDates,
        loadTimeSlots,
        startTimeRangePlayback,
        isDateAvailable,
    }
}
