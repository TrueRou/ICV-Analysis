import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useBackendApi } from './useBackendApi'
import type { GnssDataItem, UserAccessInfo, UserInfo } from '../types/api'
import type { MonitorMode, TargetDetection, TrackPoint } from '../types/monitor'

const demoTargetPool: Omit<TargetDetection, 'id' | 'confidence' | 'distance'>[] = [
  { label: '白色轿车', type: 'vehicle' },
  { label: '路侧行人', type: 'pedestrian' },
  { label: '施工锥桶', type: 'cone' },
  { label: '电动自行车', type: 'cyclist' },
  { label: '临停车辆', type: 'vehicle' },
  { label: '共享单车', type: 'cyclist' }
]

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

function createTargets(source: GnssDataItem, index: number) {
  const poolSize = (index % 3) + 1
  return Array.from({ length: poolSize }, (_, offset) => {
    const seed = demoTargetPool[(index + offset) % demoTargetPool.length]
    return {
      id: `${source.id}-target-${offset}`,
      label: seed.label,
      type: seed.type,
      confidence: 0.82 + ((index + offset) % 10) * 0.015,
      distance: 8 + ((index * 7 + offset * 5) % 24)
    } satisfies TargetDetection
  })
}

function toTrackPoint(source: GnssDataItem, index: number): TrackPoint | null {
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
    roadName: `GNSS 点位 #${source.id}`,
    status: resolveVehicleStatus(speed),
    gnssQuality: resolveGnssQuality(source.status),
    note: `来源于 GNSS 实时数据，海拔 ${Math.round(Number(source.altitude ?? 0))} m，卫星数 ${source.nsv1 ?? 0}/${source.nsv2 ?? 0}。`,
    targets: createTargets(source, index)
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

function targetTypeLabel(target: TargetDetection) {
  const lookup: Record<TargetDetection['type'], string> = {
    vehicle: '车辆',
    pedestrian: '行人',
    cone: '锥桶',
    cyclist: '骑行目标'
  }

  return lookup[target.type]
}

export function useMonitorLive(initialMode: MonitorMode = 'realtime') {
  const api = useBackendApi()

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
  const accessToken = ref('')
  const refreshToken = ref('')
  const currentUser = ref<UserInfo | null>(null)
  const currentAccess = ref<UserAccessInfo | null>(null)
  const lidarScanCount = ref<number | null>(null)
  const mwScanCount = ref<number | null>(null)

  let realtimeTimer: ReturnType<typeof setInterval> | null = null
  let playbackTimer: ReturnType<typeof setInterval> | null = null

  const playbackSpeedOptions = [
    { label: '0.5x', value: 0.5 },
    { label: '1x', value: 1 },
    { label: '2x', value: 2 },
    { label: '4x', value: 4 }
  ]

  const currentPoint = computed(() => {
    if (!displayedTrack.value.length) {
      return null
    }

    if (mode.value === 'realtime') {
      return displayedTrack.value[Math.min(realtimeIndex.value, displayedTrack.value.length - 1)] ?? displayedTrack.value[0]
    }

    if (mode.value === 'playback') {
      return displayedTrack.value[Math.min(playbackIndex.value, displayedTrack.value.length - 1)] ?? displayedTrack.value[0]
    }

    return displayedTrack.value[Math.min(analysisIndex.value, displayedTrack.value.length - 1)] ?? displayedTrack.value[0]
  })

  const selectedPoint = computed(() =>
    mode.value === 'analysis' && displayedTrack.value.length
      ? displayedTrack.value[Math.min(analysisIndex.value, displayedTrack.value.length - 1)]
      : currentPoint.value
  )

  const timelineOptions = computed(() =>
    displayedTrack.value.map((point, index) => ({
      index,
      label: formatClock(point.timestamp),
      roadName: point.roadName
    }))
  )

  const stats = computed(() => {
    const point = currentPoint.value
    if (!point) {
      return [
        { label: '车辆速度', value: '--' },
        { label: 'GNSS 状态', value: '--' },
        { label: '当前目标数', value: '--' },
        { label: '平均置信度', value: '--' }
      ]
    }

    const totalTargets = point.targets.length
    const avgConfidence = totalTargets
      ? Math.round(point.targets.reduce((sum, target) => sum + target.confidence, 0) / totalTargets * 100)
      : 0

    return [
      { label: '车辆速度', value: `${point.speed} km/h` },
      { label: 'GNSS 状态', value: point.gnssQuality },
      { label: '当前目标数', value: `${totalTargets} 个` },
      { label: '平均置信度', value: `${avgConfidence}%` }
    ]
  })

  const highlightedEvents = computed(() =>
    displayedTrack.value
      .filter(point => point.targets.length >= 2 || point.status !== '巡航中')
      .slice(0, 8)
      .map(point => ({
        id: point.id,
        title: `${formatClock(point.timestamp)} ${point.roadName}`,
        detail: point.note,
        status: point.status
      }))
  )

  const targetSummary = computed(() =>
    (selectedPoint.value?.targets ?? []).map(target => ({
      ...target,
      typeLabel: targetTypeLabel(target),
      confidenceLabel: `${Math.round(target.confidence * 100)}%`
    }))
  )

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
        api.getLaserScans(),
        api.getMillimeterWaveScans()
      ])

      if (laser.status === 'fulfilled') {
        lidarScanCount.value = laser.value.data.total
      }

      if (mw.status === 'fulfilled') {
        mwScanCount.value = mw.value.data.total
      }
    }
    catch {
      // Ignore source summary failures, they are secondary to the GNSS view.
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
      const response = await api.getAllGnssData()
      const points = response.data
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
      const response = await api.getGnssDataRange(
        formatQueryDate(startPoint.timestamp),
        formatQueryDate(endPoint.timestamp)
      )

      const points = response.data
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

  async function login() {
    authLoading.value = true
    authError.value = ''

    try {
      const authResponse = await api.createToken(username.value, password.value)
      accessToken.value = authResponse.access_token
      refreshToken.value = authResponse.refresh_token

      const [userResponse, accessResponse] = await Promise.all([
        api.getCurrentUser(accessToken.value),
        api.getCurrentUserAccess(accessToken.value)
      ])

      currentUser.value = userResponse.data
      currentAccess.value = accessResponse.data
    }
    catch (error) {
      currentUser.value = null
      currentAccess.value = null
      accessToken.value = ''
      refreshToken.value = ''
      authError.value = error instanceof Error ? error.message : '登录失败，请检查用户名和密码。'
    }
    finally {
      authLoading.value = false
    }
  }

  function logout() {
    accessToken.value = ''
    refreshToken.value = ''
    currentUser.value = null
    currentAccess.value = null
  }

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
    await loadAllGnssData()
  })

  onBeforeUnmount(() => {
    stopRealtime()
    stopPlayback()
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
    highlightedEvents,
    targetSummary,
    isPlaying,
    loading,
    errorMessage,
    backendConnected,
    username,
    password,
    authLoading,
    authError,
    currentUser,
    currentAccess,
    sourceSummary,
    accessToken,
    refreshToken,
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
    formatClock
  }
}
