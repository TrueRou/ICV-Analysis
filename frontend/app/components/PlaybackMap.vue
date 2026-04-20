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
    const carSvg = `<svg xmlns="http://www.w3.org/2000/svg" width="32" height="32" viewBox="0 0 32 32"><g fill="#409eff" stroke="#fff" stroke-width="1.5"><rect x="8" y="4" width="16" height="24" rx="5" ry="5"/><rect x="10" y="7" width="12" height="6" rx="2" ry="2" fill="#2b7cd8" stroke="none"/><rect x="10" y="21" width="12" height="4" rx="1.5" ry="1.5" fill="#2b7cd8" stroke="none"/></g></svg>`
    marker = new AMap.Marker({
      offset: new AMap.Pixel(-16, -16),
      content: carSvg,
      angle: 0,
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
  marker.setAngle(Number.isFinite(point.heading) ? point.heading : 0)
  marker.show()
})

const reset = () => {
  if (polyline) polyline.setPath([])
  if (marker) {
    marker.setAngle(0)
    marker.hide()
  }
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
