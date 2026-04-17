<template>
  <div class="relative h-full min-h-0 w-full overflow-hidden">
    <video
      ref="video"
      class="h-full w-full object-cover"
      :src="src"
      muted
      @error="onError"
      @loadeddata="onLoaded"
    />

    <div v-if="noSignal" class="absolute inset-0 flex items-center justify-center bg-black/60 text-[20px] font-bold text-red-500">
      No Signal
    </div>

    <canvas ref="canvas" class="pointer-events-none absolute left-0 top-0"></canvas>
  </div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'

const props = defineProps({
  src: String
})

const video = ref<HTMLVideoElement | null>(null)
const canvas = ref<HTMLCanvasElement | null>(null)
let ctx: CanvasRenderingContext2D | null = null

const noSignal = ref(false)

const onLoaded = () => {
  noSignal.value = false
}

const onError = () => {
  console.warn('视频加载失败:', props.src)
  noSignal.value = true
}

const sync = (time: number) => {
  if (!video.value)
    return

  if (Math.abs(video.value.currentTime - time) > 0.3) {
    video.value.currentTime = time
  }
}

const seek = (time: number) => {
  if (video.value)
    video.value.currentTime = time
}

const play = () => video.value?.play()
const pause = () => video.value?.pause()

type RadarObject = {
  x: number
  y: number
  w: number
  h: number
  type: string
}

const radarData: RadarObject[] = [
  { x: 50, y: 40, w: 60, h: 40, type: 'car' },
  { x: 120, y: 80, w: 40, h: 30, type: 'person' }
]

const drawRadar = () => {
  if (!ctx || !canvas.value)
    return

  ctx.clearRect(0, 0, canvas.value.width, canvas.value.height)

  const c = ctx
  radarData.forEach((obj) => {
    c.strokeStyle = 'red'
    c.lineWidth = 2
    c.strokeRect(obj.x, obj.y, obj.w, obj.h)

    c.fillStyle = 'red'
    c.fillText(obj.type, obj.x, obj.y - 5)
  })
}

let rafId: number | null = null

const loop = () => {
  drawRadar()
  rafId = requestAnimationFrame(loop)
}

onMounted(() => {
  if (!video.value || !canvas.value)
    return

  ctx = canvas.value.getContext('2d')

  if (!ctx)
    return

  canvas.value.width = video.value.clientWidth
  canvas.value.height = video.value.clientHeight

  loop()
})

onBeforeUnmount(() => {
  if (rafId != null) {
    cancelAnimationFrame(rafId)
    rafId = null
  }
})

defineExpose({ seek, play, pause, sync })
</script>