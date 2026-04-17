<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useAmap } from '../composables/useAmap'
import type { GnssPoint } from '../composables/usePlaybackWs'
import { wgs84ToGcj02 } from '../utils/coordTransform'
import type { MonitorMode, TrackPoint } from '../types/monitor'

const props = withDefaults(defineProps<{
  points: TrackPoint[]
  currentPoint: TrackPoint | null
  selectedPoint: TrackPoint | null
  mode: MonitorMode
  videoGnssTrail?: GnssPoint[]
  currentVideoGnssPoint?: GnssPoint | null
}>(), {
  videoGnssTrail: () => [],
  currentVideoGnssPoint: null,
})

const emit = defineEmits<{
  selectPoint: [pointId: string]
}>()

const containerRef = ref<HTMLElement | null>(null)
const loadError = ref('')
const hasError = computed(() => Boolean(loadError.value))

let map: any = null
let amapNamespace: any = null
let allTrackLine: any = null
let activeTrackLine: any = null
let currentMarker: any = null
let selectedMarker: any = null
let timelineMarkers: any[] = []
let videoTrackLine: any = null
let videoMarker: any = null

function createVehicleContent(heading: number, mode: MonitorMode) {
  const accent = mode === 'playback' ? '#ff7a00' : mode === 'analysis' ? '#0f766e' : '#2563eb'
  return `
    <div style="position:relative;width:34px;height:34px;display:flex;align-items:center;justify-content:center;">
      <div style="position:absolute;inset:0;border-radius:999px;background:${accent};opacity:.14;"></div>
      <div style="width:0;height:0;border-left:11px solid transparent;border-right:11px solid transparent;border-bottom:22px solid ${accent};transform:rotate(${heading}deg);transform-origin:center 15px;filter:drop-shadow(0 6px 10px rgba(15,23,42,.2));"></div>
    </div>
  `
}

function clearOverlays() {
  allTrackLine?.setMap?.(null)
  activeTrackLine?.setMap?.(null)
  currentMarker?.setMap?.(null)
  selectedMarker?.setMap?.(null)
  videoTrackLine?.setMap?.(null)
  videoMarker?.setMap?.(null)
  timelineMarkers.forEach(marker => marker?.setMap?.(null))
  timelineMarkers = []
  allTrackLine = null
  activeTrackLine = null
  currentMarker = null
  selectedMarker = null
  videoTrackLine = null
  videoMarker = null
}

function renderTrack() {
  if (!map || !amapNamespace || !props.points.length) {
    return
  }

  clearOverlays()

  const path = props.points.map(point => [point.lng, point.lat])
  const currentIndex = props.currentPoint
    ? props.points.findIndex(point => point.id === props.currentPoint?.id)
    : -1
  const activePath = currentIndex >= 0 ? path.slice(0, currentIndex + 1) : path

  allTrackLine = new amapNamespace.Polyline({
    path,
    strokeColor: '#93c5fd',
    strokeWeight: 7,
    strokeOpacity: 0.6,
    lineJoin: 'round',
    lineCap: 'round'
  })
  map.add(allTrackLine)

  activeTrackLine = new amapNamespace.Polyline({
    path: activePath,
    strokeColor: props.mode === 'playback' ? '#ff7a00' : props.mode === 'analysis' ? '#0f766e' : '#2563eb',
    strokeWeight: 8,
    strokeOpacity: 0.95,
    showDir: true,
    lineJoin: 'round',
    lineCap: 'round'
  })
  map.add(activeTrackLine)

  timelineMarkers = props.points.map((point) => {
    const marker = new amapNamespace.CircleMarker({
      center: [point.lng, point.lat],
      radius: point.id === props.currentPoint?.id ? 8 : 5,
      strokeColor: '#ffffff',
      strokeWeight: 2,
      fillColor: point.id === props.currentPoint?.id ? '#2563eb' : '#0f172a',
      fillOpacity: point.id === props.currentPoint?.id ? 0.95 : 0.82,
      bubble: true
    })

    marker.on?.('click', () => emit('selectPoint', point.id))
    map.add(marker)
    return marker
  })

  if (props.currentPoint) {
    currentMarker = new amapNamespace.Marker({
      position: [props.currentPoint.lng, props.currentPoint.lat],
      anchor: 'center',
      offset: new amapNamespace.Pixel(-17, -17),
      content: createVehicleContent(props.currentPoint.heading, props.mode),
      zIndex: 200
    })
    map.add(currentMarker)
    map.panTo?.([props.currentPoint.lng, props.currentPoint.lat])
  }

  if (props.selectedPoint) {
    selectedMarker = new amapNamespace.CircleMarker({
      center: [props.selectedPoint.lng, props.selectedPoint.lat],
      radius: 14,
      strokeColor: '#f97316',
      strokeWeight: 3,
      fillColor: '#fff7ed',
      fillOpacity: 0.35,
      bubble: true
    })
    map.add(selectedMarker)
  }

  if (path.length > 1) {
    map.setFitView?.([...timelineMarkers, allTrackLine], false, [80, 80, 80, 80])
  }

  renderVideoOverlay()
}

function renderVideoOverlay() {
  videoTrackLine?.setMap?.(null)
  videoMarker?.setMap?.(null)
  videoTrackLine = null
  videoMarker = null

  if (!map || !amapNamespace || !props.videoGnssTrail?.length) {
    return
  }

  const videoPath = props.videoGnssTrail.map(p => wgs84ToGcj02(p.longitude, p.latitude))

  videoTrackLine = new amapNamespace.Polyline({
    path: videoPath,
    strokeColor: '#409eff',
    strokeWeight: 4,
    strokeOpacity: 0.9,
    lineJoin: 'round',
    lineCap: 'round',
  })
  map.add(videoTrackLine)

  if (props.currentVideoGnssPoint) {
    const pos = wgs84ToGcj02(props.currentVideoGnssPoint.longitude, props.currentVideoGnssPoint.latitude)
    videoMarker = new amapNamespace.Marker({
      position: pos,
      anchor: 'center',
      offset: new amapNamespace.Pixel(-12, -12),
      content: `<div style="width:24px;height:24px;border-radius:50%;background:#409eff;border:3px solid #fff;box-shadow:0 0 6px rgba(0,0,0,0.3);"></div>`,
      zIndex: 210,
    })
    map.add(videoMarker)
  }
}

onMounted(async () => {
  try {
    amapNamespace = await useAmap()

    if (!containerRef.value) {
      throw new Error('地图容器不存在，无法初始化。')
    }

    map = new amapNamespace.Map(containerRef.value, {
      viewMode: '2D',
      resizeEnable: true,
      zoom: 14,
      pitch: 50,
      rotation: -10,
      mapStyle: 'amap://styles/whitesmoke'
    })

    if (amapNamespace.ToolBar) {
      map.addControl?.(new amapNamespace.ToolBar({ position: 'RB' }))
    }

    if (amapNamespace.Scale) {
      map.addControl?.(new amapNamespace.Scale())
    }

    renderTrack()
  }
  catch (error) {
    loadError.value = error instanceof Error ? error.message : '地图加载失败，请稍后重试。'
  }
})

watch(
  () => [props.points, props.currentPoint, props.selectedPoint, props.mode],
  () => {
    renderTrack()
  },
  { deep: true }
)

watch(
  () => [props.videoGnssTrail, props.currentVideoGnssPoint],
  () => {
    renderVideoOverlay()
  },
  { deep: true }
)

onBeforeUnmount(() => {
  clearOverlays()
  map?.destroy?.()
  map = null
})
</script>

<template>
  <div class="map-shell">
    <div v-if="hasError" class="map-status map-status--error">
      <p class="map-status__title">高德地图加载失败</p>
      <p class="map-status__detail">{{ loadError }}</p>
      <p class="map-status__hint">请检查 `frontend/.env` 中的高德 Key 配置是否完整。</p>
    </div>
    <div v-else ref="containerRef" class="map-canvas" />
  </div>
</template>

<style scoped>
.map-shell {
  position: relative;
  width: 100%;
  height: 100%;
  min-height: 100%;
  border-radius: 28px;
  overflow: hidden;
  background: linear-gradient(160deg, #dbeafe, #f8fafc 50%, #e2e8f0);
}

.map-canvas {
  width: 100%;
  height: 100%;
  min-height: 100%;
}

.map-status {
  display: flex;
  width: 100%;
  min-height: 100%;
  padding: 32px;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 10px;
  text-align: center;
}

.map-status--error {
  color: #b42318;
  background: linear-gradient(160deg, #fff1f2, #fff7ed);
}

.map-status__title {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
}

.map-status__detail,
.map-status__hint {
  margin: 0;
  font-size: 14px;
  line-height: 1.7;
}
</style>
