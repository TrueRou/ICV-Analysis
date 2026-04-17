<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import type { GnssPoint } from '~/composables/usePlaybackWs'
import { wgs84ToGcj02 } from '~/utils/coordTransform'

const props = defineProps<{
  gnssTrail: GnssPoint[]
  currentPoint: GnssPoint | null
}>()

const containerRef = ref<HTMLElement | null>(null)
const loadError = ref('')

let map: any = null
let polyline: any = null
let marker: any = null
let hasAutoFit = false

const hasError = computed(() => Boolean(loadError.value))

onMounted(async () => {
  try {
    const AMap = await useAmap() as any

    if (!containerRef.value) {
      throw new Error('Map container is unavailable.')
    }

    map = new AMap.Map(containerRef.value, {
      viewMode: '2D',
      resizeEnable: true,
      zoom: 15,
      center: [116.397428, 39.90923],
    })

    if (AMap.ToolBar) map.addControl(new AMap.ToolBar())
    if (AMap.Scale) map.addControl(new AMap.Scale())

    // init polyline
    polyline = new AMap.Polyline({
      strokeColor: '#409eff',
      strokeWeight: 4,
      strokeOpacity: 0.9,
      lineJoin: 'round',
      lineCap: 'round',
    })
    map.add(polyline)

    // init marker
    marker = new AMap.Marker({
      offset: new AMap.Pixel(-12, -12),
      content: `<div style="width:24px;height:24px;border-radius:50%;background:#409eff;border:3px solid #fff;box-shadow:0 0 6px rgba(0,0,0,0.3);"></div>`,
    })
    map.add(marker)
    marker.hide()
  }
  catch (error) {
    loadError.value = error instanceof Error ? error.message : '地图加载失败'
  }
})

watch(() => props.gnssTrail, (trail) => {
  if (!polyline || !map || trail.length === 0) return

  const path = trail.map(p => wgs84ToGcj02(p.longitude, p.latitude))
  polyline.setPath(path)

  // auto fit view on first batch of points
  if (!hasAutoFit && trail.length >= 3) {
    map.setFitView([polyline], false, [50, 50, 50, 50])
    hasAutoFit = true
  }
}, { deep: true })

watch(() => props.currentPoint, (point) => {
  if (!marker || !point) return

  marker.setPosition(wgs84ToGcj02(point.longitude, point.latitude))
  marker.show()
})

const reset = () => {
  if (polyline) polyline.setPath([])
  if (marker) marker.hide()
  hasAutoFit = false
}

onBeforeUnmount(() => {
  map?.destroy?.()
  map = null
})

defineExpose({ reset })
</script>

<template>
  <div class="relative h-full min-h-0 w-full bg-[#e5eef7]">
    <div v-if="hasError" class="flex h-full items-center justify-center bg-[#fef3f2] p-6 text-center text-[#b42318]">
      <p>{{ loadError }}</p>
    </div>
    <div v-else ref="containerRef" class="h-full w-full" />
  </div>
</template>
