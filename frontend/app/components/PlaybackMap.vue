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
const is3D = ref(false)

let map: any = null
let polyline: any = null
let marker: any = null
let hasAutoFit = false

const hasError = computed(() => Boolean(loadError.value))

const toggleViewMode = () => {
  if (!map) return
  is3D.value = !is3D.value
  map.setPitch(is3D.value ? 60 : 0)
}

onMounted(async () => {
  try {
    const AMap = await useAmap() as any

    if (!containerRef.value) {
      throw new Error('Map container is unavailable.')
    }

    map = new AMap.Map(containerRef.value, {
      viewMode: '3D',
      pitch: 0,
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

    <div v-if="!hasError" class="absolute right-3 top-3 z-10 flex items-center gap-2 rounded-lg bg-white/90 px-3 py-1.5 shadow-md backdrop-blur-sm">
      <span class="text-xs font-medium" :class="is3D ? 'text-gray-400' : 'text-blue-600'">2D</span>
      <button
        class="relative h-5 w-9 cursor-pointer rounded-full border-none transition-colors duration-200"
        :class="is3D ? 'bg-blue-500' : 'bg-gray-300'"
        @click="toggleViewMode"
      >
        <span
          class="absolute top-0.5 h-4 w-4 rounded-full bg-white shadow transition-transform duration-200"
          :class="is3D ? 'left-0 translate-x-4' : 'left-0.5 translate-x-0'"
        />
      </button>
      <span class="text-xs font-medium" :class="is3D ? 'text-blue-600' : 'text-gray-400'">3D</span>
    </div>
  </div>
</template>
