<template>
  <div class="cam-thumb" :class="{ 'cam-thumb--active': !!frameBuffer }">
    <canvas v-if="frameBuffer" ref="canvasRef" class="cam-thumb__canvas" />
    <span v-else class="cam-thumb__label">{{ position }}</span>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, ref, watch } from 'vue'

const props = defineProps<{
  frameBuffer: ArrayBuffer | null
  position: string
}>()

const canvasRef = ref<HTMLCanvasElement | null>(null)
const THUMBNAIL_FPS = 8

const latestFrameBuffer = ref<ArrayBuffer | null>(null)
const isRendering = ref(false)

let renderRafId: number | null = null
let renderDelayTimer: ReturnType<typeof setTimeout> | null = null
let lastRenderedAt = 0

async function flushLatestFrame() {
  if (isRendering.value || !latestFrameBuffer.value) return

  const canvas = canvasRef.value
  if (!canvas) return

  isRendering.value = true
  const buffer = latestFrameBuffer.value
  latestFrameBuffer.value = null

  try {
    const bitmap = await createImageBitmap(new Blob([buffer]))
    const ctx = canvas.getContext('2d')
    if (!ctx) {
      bitmap.close()
      return
    }

    const w = canvas.clientWidth || 90
    const h = canvas.clientHeight || 55
    if (canvas.width !== w || canvas.height !== h) {
      canvas.width = w
      canvas.height = h
    }

    ctx.clearRect(0, 0, w, h)
    const scale = Math.min(w / bitmap.width, h / bitmap.height)
    const dw = bitmap.width * scale
    const dh = bitmap.height * scale
    ctx.drawImage(bitmap, (w - dw) / 2, (h - dh) / 2, dw, dh)
    bitmap.close()
    lastRenderedAt = performance.now()
  } catch {
    // ignore broken frame
  } finally {
    isRendering.value = false
    if (latestFrameBuffer.value) {
      scheduleRender()
    }
  }
}

function scheduleRender() {
  if (renderRafId !== null || renderDelayTimer) return
  if (!latestFrameBuffer.value) return

  const minInterval = 1000 / THUMBNAIL_FPS
  const waitMs = Math.max(0, minInterval - (performance.now() - lastRenderedAt))
  if (waitMs > 0) {
    renderDelayTimer = setTimeout(() => {
      renderDelayTimer = null
      scheduleRender()
    }, waitMs)
    return
  }

  renderRafId = requestAnimationFrame(() => {
    renderRafId = null
    void flushLatestFrame()
  })
}

function clearRenderSchedulers() {
  if (renderRafId !== null) {
    cancelAnimationFrame(renderRafId)
    renderRafId = null
  }
  if (renderDelayTimer) {
    clearTimeout(renderDelayTimer)
    renderDelayTimer = null
  }
}

watch(() => props.frameBuffer, (buffer) => {
  if (!buffer) return
  latestFrameBuffer.value = buffer
  scheduleRender()
})

onBeforeUnmount(() => {
  clearRenderSchedulers()
})
</script>

<style scoped>
.cam-thumb {
  width: 90px;
  height: 55px;
  border-radius: 8px;
  overflow: hidden;
  background: rgba(0, 0, 0, 0.06);
  border: 1px solid rgba(148, 163, 184, 0.15);
  display: flex;
  align-items: center;
  justify-content: center;
}

.cam-thumb--active {
  border-color: rgba(59, 130, 246, 0.4);
}

.cam-thumb__canvas {
  width: 100%;
  height: 100%;
  display: block;
}

.cam-thumb__label {
  font-size: 11px;
  color: #94a3b8;
  user-select: none;
}
</style>
