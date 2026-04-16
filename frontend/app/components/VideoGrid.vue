<template>
  <div class="grid min-h-0 flex-1 grid-cols-3 grid-rows-2 gap-1.25 overflow-hidden">
    <VideoPlayer v-for="(v, i) in videos" :key="i" ref="players" :src="v" />
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import VideoPlayer from './VideoPlayer.vue'

type PlayerRef = {
  sync?: (time: number) => void
  seek: (time: number) => void
  play: () => void
  pause: () => void
}

const players = ref<PlayerRef[]>([])

const videos = [
  '/videos/front.mp4',
  '/videos/rear.mp4',
  '/videos/left.mp4',
  '/videos/right.mp4',
  '/videos/side1.mp4',
  '/videos/side2.mp4'
]

const syncToTime = (time: number) => {
  players.value.forEach((p) => {
    if (p.sync) {
      p.sync(time)
      return
    }
    p.seek(time)
  })
}

const seekAll = (time: number) => {
  players.value.forEach(p => p.seek(time))
}

const playAll = () => {
  players.value.forEach(p => p.play())
}

const pauseAll = () => {
  players.value.forEach(p => p.pause())
}

defineExpose({ seekAll, playAll, pauseAll, syncToTime })
</script>