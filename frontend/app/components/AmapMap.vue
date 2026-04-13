<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

type AMapInstance = {
  destroy?: () => void
  addControl?: (control: unknown) => void
}

const containerRef = ref<HTMLElement | null>(null)
const loadError = ref('')
let map: AMapInstance | null = null

const hasError = computed(() => Boolean(loadError.value))

onMounted(async () => {
  try {
const AMap = await useAmap()

    if (!containerRef.value) {
      throw new Error('Map container is unavailable.')
    }

    map = new AMap.Map(containerRef.value, {
      viewMode: '2D',
      resizeEnable: true,
      zoomEnable: true,
      dragEnable: true,
      scrollWheel: true,
      doubleClickZoom: true,
      keyboardEnable: true,
      zoom: 11,
      center: [116.397428, 39.90923]
    })

    if (AMap.ToolBar) {
      map.addControl?.(new AMap.ToolBar())
    }

    if (AMap.Scale) {
      map.addControl?.(new AMap.Scale())
    }
  }
  catch (error) {
    loadError.value = error instanceof Error ? error.message : '地图加载失败，请稍后重试。'
  }
})

onBeforeUnmount(() => {
  map?.destroy?.()
  map = null
})
</script>

<template>
  <div class="map-shell">
    <div v-if="hasError" class="map-status map-status--error">
      <p>高德地图加载失败</p>
      <p class="map-status__detail">{{ loadError }}</p>
    </div>
    <div v-else ref="containerRef" class="map-canvas" />
  </div>
</template>

<style scoped>
.map-shell {
  position: relative;
  width: 100%;
  height: 100%;
  min-height: 100vh;
  background: #e5eef7;
}

.map-canvas {
  width: 100%;
  height: 100%;
}

.map-status {
  display: flex;
  height: 100%;
  min-height: 100vh;
  padding: 24px;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 8px;
  text-align: center;
}

.map-status--error {
  color: #b42318;
  background: #fef3f2;
}

.map-status__detail {
  color: #7a271a;
  font-size: 14px;
}
</style>
