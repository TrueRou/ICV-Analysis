import { computed, onBeforeUnmount, ref, watch } from 'vue'
import type { MonitorMode, TargetDetection, TrackPoint } from '../types/monitor'

const demoTrack: TrackPoint[] = [
  {
    id: 'p01',
    timestamp: '2026-04-15T10:00:00+08:00',
    lng: 116.397428,
    lat: 39.90923,
    heading: 18,
    speed: 22,
    roadName: '园区北路',
    status: '巡航中',
    gnssQuality: 'RTK Fix',
    note: '进入监控区域，地图完成初始化。',
    targets: [
      { id: 't01', label: '白色轿车', type: 'vehicle', confidence: 0.96, distance: 18 },
      { id: 't02', label: '路侧行人', type: 'pedestrian', confidence: 0.89, distance: 31 }
    ]
  },
  {
    id: 'p02',
    timestamp: '2026-04-15T10:00:20+08:00',
    lng: 116.39836,
    lat: 39.90978,
    heading: 24,
    speed: 24,
    roadName: '园区北路',
    status: '巡航中',
    gnssQuality: 'RTK Fix',
    note: '车辆沿北路东行，目标数量稳定。',
    targets: [
      { id: 't03', label: '银色 SUV', type: 'vehicle', confidence: 0.95, distance: 21 },
      { id: 't04', label: '施工锥桶', type: 'cone', confidence: 0.93, distance: 12 }
    ]
  },
  {
    id: 'p03',
    timestamp: '2026-04-15T10:00:40+08:00',
    lng: 116.39958,
    lat: 39.91031,
    heading: 35,
    speed: 26,
    roadName: '园区北路',
    status: '巡航中',
    gnssQuality: 'RTK Fix',
    note: '接近十字路口，开始采集更多目标。',
    targets: [
      { id: 't05', label: '货运三轮', type: 'cyclist', confidence: 0.82, distance: 14 },
      { id: 't06', label: '白色轿车', type: 'vehicle', confidence: 0.91, distance: 22 },
      { id: 't07', label: '路侧行人', type: 'pedestrian', confidence: 0.87, distance: 29 }
    ]
  },
  {
    id: 'p04',
    timestamp: '2026-04-15T10:01:00+08:00',
    lng: 116.40074,
    lat: 39.91084,
    heading: 47,
    speed: 19,
    roadName: '创新大道',
    status: '减速观察',
    gnssQuality: 'RTK Float',
    note: '路口出现汇流，车辆减速。',
    targets: [
      { id: 't08', label: '黑色轿车', type: 'vehicle', confidence: 0.97, distance: 10 },
      { id: 't09', label: '路侧行人', type: 'pedestrian', confidence: 0.92, distance: 17 },
      { id: 't10', label: '共享单车', type: 'cyclist', confidence: 0.8, distance: 25 }
    ]
  },
  {
    id: 'p05',
    timestamp: '2026-04-15T10:01:20+08:00',
    lng: 116.40171,
    lat: 39.91146,
    heading: 61,
    speed: 12,
    roadName: '创新大道',
    status: '减速观察',
    gnssQuality: 'RTK Float',
    note: '感知目标增多，适合切到分析视角查看。',
    targets: [
      { id: 't11', label: '电动自行车', type: 'cyclist', confidence: 0.9, distance: 8 },
      { id: 't12', label: '黑色轿车', type: 'vehicle', confidence: 0.95, distance: 13 },
      { id: 't13', label: '快递车', type: 'vehicle', confidence: 0.83, distance: 27 }
    ]
  },
  {
    id: 'p06',
    timestamp: '2026-04-15T10:01:40+08:00',
    lng: 116.40288,
    lat: 39.91205,
    heading: 74,
    speed: 9,
    roadName: '创新大道',
    status: '停车校验',
    gnssQuality: 'RTK Fix',
    note: '短暂停车，对关键障碍物进行校验。',
    targets: [
      { id: 't14', label: '施工锥桶', type: 'cone', confidence: 0.98, distance: 6 },
      { id: 't15', label: '路侧行人', type: 'pedestrian', confidence: 0.88, distance: 15 }
    ]
  },
  {
    id: 'p07',
    timestamp: '2026-04-15T10:02:00+08:00',
    lng: 116.40404,
    lat: 39.9126,
    heading: 82,
    speed: 15,
    roadName: '创新大道',
    status: '巡航中',
    gnssQuality: 'RTK Fix',
    note: '重新起步，继续向东推进。',
    targets: [
      { id: 't16', label: '银色 SUV', type: 'vehicle', confidence: 0.93, distance: 19 },
      { id: 't17', label: '快递车', type: 'vehicle', confidence: 0.86, distance: 24 }
    ]
  },
  {
    id: 'p08',
    timestamp: '2026-04-15T10:02:20+08:00',
    lng: 116.40542,
    lat: 39.91305,
    heading: 95,
    speed: 23,
    roadName: '创新大道',
    status: '巡航中',
    gnssQuality: 'RTK Fix',
    note: 'GNSS 与轨迹匹配稳定，适合演示实时刷新。',
    targets: [
      { id: 't18', label: '白色轿车', type: 'vehicle', confidence: 0.94, distance: 18 },
      { id: 't19', label: '路侧行人', type: 'pedestrian', confidence: 0.9, distance: 32 }
    ]
  },
  {
    id: 'p09',
    timestamp: '2026-04-15T10:02:40+08:00',
    lng: 116.40655,
    lat: 39.91327,
    heading: 109,
    speed: 27,
    roadName: '东联络线',
    status: '巡航中',
    gnssQuality: 'RTK Fix',
    note: '驶入联络线，车速提高。',
    targets: [
      { id: 't20', label: '黑色轿车', type: 'vehicle', confidence: 0.96, distance: 16 },
      { id: 't21', label: '共享单车', type: 'cyclist', confidence: 0.78, distance: 28 }
    ]
  },
  {
    id: 'p10',
    timestamp: '2026-04-15T10:03:00+08:00',
    lng: 116.40776,
    lat: 39.91348,
    heading: 121,
    speed: 25,
    roadName: '东联络线',
    status: '巡航中',
    gnssQuality: 'RTK Fix',
    note: '轨迹平滑，回放时可以重点展示车头朝向。',
    targets: [
      { id: 't22', label: '白色轿车', type: 'vehicle', confidence: 0.91, distance: 20 },
      { id: 't23', label: '行人', type: 'pedestrian', confidence: 0.87, distance: 26 }
    ]
  },
  {
    id: 'p11',
    timestamp: '2026-04-15T10:03:20+08:00',
    lng: 116.40894,
    lat: 39.91361,
    heading: 137,
    speed: 18,
    roadName: '东联络线',
    status: '减速观察',
    gnssQuality: 'GPS',
    note: '定位质量下降，界面上可观察状态变化。',
    targets: [
      { id: 't24', label: '临停车辆', type: 'vehicle', confidence: 0.85, distance: 11 },
      { id: 't25', label: '施工锥桶', type: 'cone', confidence: 0.96, distance: 7 }
    ]
  },
  {
    id: 'p12',
    timestamp: '2026-04-15T10:03:40+08:00',
    lng: 116.41016,
    lat: 39.91384,
    heading: 152,
    speed: 14,
    roadName: '东联络线',
    status: '停车校验',
    gnssQuality: 'RTK Fix',
    note: '完成本段巡检，适合切到分析模式查看该时刻详情。',
    targets: [
      { id: 't26', label: '临停车辆', type: 'vehicle', confidence: 0.92, distance: 9 },
      { id: 't27', label: '路侧行人', type: 'pedestrian', confidence: 0.9, distance: 14 },
      { id: 't28', label: '电动自行车', type: 'cyclist', confidence: 0.84, distance: 19 }
    ]
  }
]

const playbackSpeedOptions = [
  { label: '0.5x', value: 0.5 },
  { label: '1x', value: 1 },
  { label: '2x', value: 2 },
  { label: '4x', value: 4 }
]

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

export function useMonitorDemo(initialMode: MonitorMode = 'realtime') {
  const mode = ref<MonitorMode>(initialMode)
  const realtimeIndex = ref(0)
  const playbackStart = ref(2)
  const playbackEnd = ref(demoTrack.length - 1)
  const playbackIndex = ref(2)
  const playbackSpeed = ref(1)
  const isPlaying = ref(false)
  const analysisIndex = ref(demoTrack.length - 1)

  let realtimeTimer: ReturnType<typeof setInterval> | null = null
  let playbackTimer: ReturnType<typeof setInterval> | null = null

  const timelineOptions = computed(() =>
    demoTrack.map((point, index) => ({
      index,
      label: formatClock(point.timestamp),
      roadName: point.roadName
    }))
  )

  const visiblePlaybackTrack = computed(() =>
    demoTrack.slice(playbackStart.value, playbackEnd.value + 1)
  )

  const currentPoint = computed((): TrackPoint => {
    if (mode.value === 'realtime') {
      return demoTrack[realtimeIndex.value] ?? demoTrack[0]!
    }

    if (mode.value === 'playback') {
      return demoTrack[playbackIndex.value] ?? demoTrack[0]!
    }

    return demoTrack[analysisIndex.value] ?? demoTrack[0]!
  })

  const selectedPoint = computed((): TrackPoint =>
    mode.value === 'analysis' ? demoTrack[analysisIndex.value] ?? demoTrack[0]! : currentPoint.value
  )

  const displayedTrack = computed(() => {
    if (mode.value === 'playback') {
      return visiblePlaybackTrack.value
    }

    return demoTrack
  })

  const stats = computed(() => {
    const point = currentPoint.value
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
    demoTrack
      .filter(point => point.targets.length >= 3 || point.status !== '巡航中')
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
    const total = Math.max(playbackEnd.value - playbackStart.value, 1)
    return Math.round(((playbackIndex.value - playbackStart.value) / total) * 100)
  })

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
      realtimeIndex.value = (realtimeIndex.value + 1) % demoTrack.length
      analysisIndex.value = realtimeIndex.value
    }, 2500)
  }

  function startPlayback() {
    stopPlayback()
    isPlaying.value = true
    playbackTimer = setInterval(() => {
      if (playbackIndex.value >= playbackEnd.value) {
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
    playbackIndex.value = Math.min(Math.max(playbackIndex.value, playbackStart.value), playbackEnd.value)
  }

  function seekPlayback(nextIndex: number) {
    playbackIndex.value = Math.min(Math.max(nextIndex, playbackStart.value), playbackEnd.value)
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

  watch(mode, (nextMode) => {
    if (nextMode === 'realtime') {
      stopPlayback()
      startRealtime()
      return
    }

    stopRealtime()

    if (nextMode === 'playback') {
      playbackIndex.value = Math.min(Math.max(playbackIndex.value, playbackStart.value), playbackEnd.value)
      analysisIndex.value = playbackIndex.value
      return
    }

    stopPlayback()
    analysisIndex.value = currentPoint.value ? demoTrack.findIndex(point => point.id === currentPoint.value?.id) : 0
  }, { immediate: true })

  watch([playbackStart, playbackEnd], ([start, end]) => {
    if (playbackIndex.value < start || playbackIndex.value > end) {
      playbackIndex.value = start
    }
  })

  onBeforeUnmount(() => {
    stopRealtime()
    stopPlayback()
  })

  return {
    mode,
    allPoints: demoTrack,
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
