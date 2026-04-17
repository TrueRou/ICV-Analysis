import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useICVApi, type GnssData } from './useICVApi'
import { useAuth } from './useAuth'
import { usePlaybackWs } from './usePlaybackWs'
import type { MonitorMode, TrackPoint, VideoPlaybackState } from '../types/monitor'

function normalizeTimestamp(value?: string) {
  if (!value) {
    return new Date().toISOString()
  }

  const normalized = value.includes('T') ? value : value.replace(' ', 'T')
  return normalized.includes('+') || normalized.endsWith('Z') ? normalized : `${normalized}+08:00`
}

function formatQueryDate(value: string) {
  const date = new Date(value)
  const year = date.getFullYear()
  const month = `${date.getMonth() + 1}`.padStart(2, '0')
  const day = `${date.getDate()}`.padStart(2, '0')
  const hour = `${date.getHours()}`.padStart(2, '0')
  const minute = `${date.getMinutes()}`.padStart(2, '0')
  const second = `${date.getSeconds()}`.padStart(2, '0')
  return `${year}-${month}-${day} ${hour}:${minute}:${second}`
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

function resolveVehicleStatus(speed: number) {
  if (speed <= 2) {
    return '停车校验' as const
  }
  if (speed <= 8) {
    return '减速观察' as const
  }
  return '巡航中' as const
}

function toTrackPoint(source: GnssData, _index: number): TrackPoint | null {
  if (typeof source.latitude !== 'number' || typeof source.longitude !== 'number') {
    return null
  }
  const speed = Number(source.v ?? 0)
  const timestamp = normalizeTimestamp(source.timestamp)

  return {
    id: `gnss-${source.id}`,
    timestamp,
    lng: source.longitude,
    lat: source.latitude,
    heading: Number(source.heading ?? 0),
    speed: Math.round(speed),
    status: resolveVehicleStatus(speed),
    gnssQuality: resolveGnssQuality(source.status),
    note: `来源于 GNSS 实时数据，海拔 ${Math.round(Number(source.altitude ?? 0))} m，卫星数 ${source.nsv1 ?? 0}/${source.nsv2 ?? 0}。`,
  }
}

function formatClock(timestamp: string) {
  return new Intl.DateTimeFormat('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false
  }).format(new Date(timestamp))
}

interface VideoFile {
  id: number
  fileName: string
  fileSize: number
  uploadTime: string
}

export function useMonitorLive(initialMode: MonitorMode = 'realtime') {
  const api = useICVApi()
  const auth = useAuth()
  const config = useRuntimeConfig()
  const playbackWs = usePlaybackWs()

  const mode = ref<MonitorMode>(initialMode)
  const allPoints = ref<TrackPoint[]>([])
  const displayedTrack = ref<TrackPoint[]>([])
  const realtimeIndex = ref(0)
  const playbackStart = ref(0)
  const playbackEnd = ref(0)
  const playbackIndex = ref(0)
  const playbackSpeed = ref(1)
  const isPlaying = ref(false)
  const analysisIndex = ref(0)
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
  const selectedVideoId = ref<number | null>(null)
  const videosLoading = ref(false)
  const showVideo = ref(false)
  const showGnssSelector = ref(false)
  const gnssTimestamps = ref<string[]>([])
  const selectedGnssStartTime = ref<string | null>(null)
  const gnssTimestampsLoading = ref(false)

  let realtimeTimer: ReturnType<typeof setInterval> | null = null
  let playbackTimer: ReturnType<typeof setInterval> | null = null

  const playbackSpeedOptions = [
    { label: '0.5x', value: 0.5 },
    { label: '1x', value: 1 },
    { label: '2x', value: 2 },
    { label: '4x', value: 4 }
  ]

  const currentPoint = computed((): TrackPoint | null => {
    if (!displayedTrack.value.length) {
      return null
    }

    if (mode.value === 'realtime') {
      return displayedTrack.value[Math.min(realtimeIndex.value, displayedTrack.value.length - 1)] ?? null
    }

    if (mode.value === 'playback') {
      return displayedTrack.value[Math.min(playbackIndex.value, displayedTrack.value.length - 1)] ?? null
    }

    return displayedTrack.value[Math.min(analysisIndex.value, displayedTrack.value.length - 1)] ?? null
  })

  const selectedPoint = computed((): TrackPoint | null =>
    mode.value === 'analysis' && displayedTrack.value.length
      ? displayedTrack.value[Math.min(analysisIndex.value, displayedTrack.value.length - 1)] ?? null
      : currentPoint.value
  )

  const timelineOptions = computed(() =>
    displayedTrack.value.map((point, index) => ({
      index,
      label: formatClock(point.timestamp),
    }))
  )

  // Video playback derived state
  const videoPlaybackState = computed((): VideoPlaybackState => {
    if (playbackWs.status.value === 'connecting') return 'connecting'
    if (playbackWs.status.value === 'error') return 'error'
    if (playbackWs.currentFrame.value?.state === 'playing') return 'playing'
    if (playbackWs.currentFrame.value?.state === 'paused') return 'paused'
    if (playbackWs.currentFrame.value?.state === 'finished') return 'finished'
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
    if (!frame) return ''
    return `${frame.frameIndex + 1} / ${frame.totalFrames}`
  })

  const currentVideoGnssPoint = computed(() => playbackWs.currentFrame.value?.gnss ?? null)

  const stats = computed(() => {
    const point = currentPoint.value
    return [
      { label: '车辆速度', value: point ? `${point.speed} km/h` : '--' },
      { label: 'GNSS 状态', value: point?.gnssQuality ?? '--' },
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
    { label: 'GNSS轨迹', value: allPoints.value.length ? `${allPoints.value.length} 条` : '未加载' },
    { label: '激光雷达数据', value: lidarScanCount.value == null ? '未查询' : `${lidarScanCount.value} 条` },
    { label: '毫米波雷达数据', value: mwScanCount.value == null ? '未查询' : `${mwScanCount.value} 条` }
  ])

  async function loadSourceSummary() {
    try {
      const [laser, mw] = await Promise.allSettled([
        api.listLidarScans({ page: 1, pageSize: 5 }),
        api.listMillimeterWaveScans({ page: 1, pageSize: 5 })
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
    realtimeIndex.value = 0
    analysisIndex.value = 0
  }

  async function loadAllGnssData() {
    loading.value = true
    errorMessage.value = ''

    try {
      const gnssData = await api.listAllGnssData()
      const points = gnssData
        .map(toTrackPoint)
        .filter((point): point is TrackPoint => point !== null)
        .sort((a, b) => new Date(a.timestamp).getTime() - new Date(b.timestamp).getTime())

      if (!points.length) {
        throw new Error('GNSS 接口已连接，但当前没有可展示的数据。')
      }

      applyTrack(points)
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
        formatQueryDate(endPoint.timestamp)
      )

      const points = gnssData
        .map(toTrackPoint)
        .filter((point): point is TrackPoint => point !== null)
        .sort((a, b) => new Date(a.timestamp).getTime() - new Date(b.timestamp).getTime())

      displayedTrack.value = points.length ? points : allPoints.value.slice(playbackStart.value, playbackEnd.value + 1)
      playbackIndex.value = 0
      analysisIndex.value = 0
    }
    catch {
      displayedTrack.value = allPoints.value.slice(playbackStart.value, playbackEnd.value + 1)
      playbackIndex.value = 0
      analysisIndex.value = 0
    }
  }

  // Video playback controls
  function startVideoPlayback(videoId: number, gnssStartTime?: string) {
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
    playbackWs.stop()
    playbackWs.disconnect()
  }

  function toggleVideoPause() {
    if (playbackWs.currentFrame.value?.state === 'paused') {
      playbackWs.resume()
    } else {
      playbackWs.pause()
    }
  }

  function seekVideoFrame(index: number) {
    playbackWs.seek(index)
  }

  function confirmGnssStartTime() {
    if (!selectedVideoId.value || !selectedGnssStartTime.value) return
    showGnssSelector.value = false
    startVideoPlayback(selectedVideoId.value, selectedGnssStartTime.value)
  }

  // Watch for GNSS mismatch on video playback
  watch(() => playbackWs.playbackInfo.value, async (info) => {
    if (info && !info.hasGnss) {
      showGnssSelector.value = true
      gnssTimestampsLoading.value = true
      try {
        gnssTimestamps.value = await api.listGnssTimestamps()
      } catch {
        gnssTimestamps.value = []
      } finally {
        gnssTimestampsLoading.value = false
      }
    } else {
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

  // GNSS track playback timers
  function stopRealtime() {
    if (realtimeTimer) {
      clearInterval(realtimeTimer)
      realtimeTimer = null
    }
  }

  function stopPlayback() {
    if (playbackTimer) {
      clearInterval(playbackTimer)
      playbackTimer = null
    }
    isPlaying.value = false
  }

  function startRealtime() {
    stopRealtime()
    realtimeTimer = setInterval(() => {
      realtimeIndex.value = displayedTrack.value.length
        ? (realtimeIndex.value + 1) % displayedTrack.value.length
        : 0
      analysisIndex.value = realtimeIndex.value
    }, 2500)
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
      analysisIndex.value = playbackIndex.value
    }, Math.max(300, 1200 / playbackSpeed.value))
  }

  function setMode(nextMode: MonitorMode) {
    mode.value = nextMode
  }

  function setPlaybackRange(start: number, end: number) {
    playbackStart.value = Math.min(start, end)
    playbackEnd.value = Math.max(start, end)
  }

  function seekPlayback(nextIndex: number) {
    playbackIndex.value = Math.min(Math.max(nextIndex, 0), Math.max(displayedTrack.value.length - 1, 0))
    analysisIndex.value = playbackIndex.value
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

  function setAnalysisPoint(index: number) {
    analysisIndex.value = index
    if (mode.value !== 'analysis') {
      mode.value = 'analysis'
    }
  }

  function setPlaybackSpeed(value: number) {
    playbackSpeed.value = value
    if (isPlaying.value) {
      startPlayback()
    }
  }

  watch(mode, async (nextMode) => {
    if (nextMode === 'realtime') {
      stopPlayback()
      displayedTrack.value = allPoints.value
      playbackIndex.value = 0
      analysisIndex.value = realtimeIndex.value
      startRealtime()
      return
    }

    stopRealtime()

    if (nextMode === 'playback') {
      await refreshPlaybackRange()
      return
    }

    stopPlayback()
    analysisIndex.value = currentPoint.value ? displayedTrack.value.findIndex(point => point.id === currentPoint.value?.id) : 0
  }, { immediate: true })

  watch([playbackStart, playbackEnd], async () => {
    if (mode.value === 'playback') {
      await refreshPlaybackRange()
    }
  })

  onMounted(async () => {
    await Promise.all([loadAllGnssData(), loadVideoFiles()])
  })

  onBeforeUnmount(() => {
    stopRealtime()
    stopPlayback()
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
    videoGnssTrail: playbackWs.gnssTrail,
    currentVideoGnssPoint,
    currentImageUrl: playbackWs.currentImageUrl,
    currentVideoFrame: playbackWs.currentFrame,
    videoPlaybackInfo: playbackWs.playbackInfo,
    wsStatus: playbackWs.status,
    wsError: playbackWs.errorMessage,

    // Methods
    login,
    logout,
    loadAllGnssData,
    setMode,
    setPlaybackRange,
    seekPlayback,
    togglePlayback,
    stepPlayback,
    setAnalysisPoint,
    setPlaybackSpeed,
    formatClock,
    startVideoPlayback,
    stopVideoPlayback,
    toggleVideoPause,
    seekVideoFrame,
    confirmGnssStartTime,
  }
}
