<template>
  <div class="grid h-screen w-full grid-cols-[30vw_minmax(0,1fr)] overflow-hidden">
    <aside class="overflow-hidden border-r border-[#ddd] bg-white">
      <ControlPanel @openCamera="toggleCamera" />
    </aside>

    <main class="relative h-full w-full">
      <AmapMap />

      <div v-if="showCamera" class="absolute inset-0 z-999 flex h-full w-full flex-col overflow-hidden bg-black">
        <div class="min-h-0 flex-1">
          <VideoGrid ref="videoGrid" />
        </div>

        <TimelineBar
          class="h-15 shrink-0"
          @time-change="onTimeChange"
          @play="onPlay"
          @pause="onPause"
        />
      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import AmapMap from '~/components/AmapMap.vue'
import ControlPanel from '~/components/ControlPanel.vue'
import TimelineBar from '~/components/TimelineBar.vue'
import VideoGrid from '~/components/VideoGrid.vue'

const showCamera = ref(false)

type VideoGridRef = {
  syncToTime?: (time: number) => void
  seekAll: (time: number) => void
  playAll: () => void
  pauseAll: () => void
}

const videoGrid = ref<VideoGridRef | null>(null)

const toggleCamera = () => {
  showCamera.value = !showCamera.value
}

const onTimeChange = (time: number) => {
  if (videoGrid.value?.syncToTime) {
    videoGrid.value.syncToTime(time)
    return
  }

  videoGrid.value?.seekAll(time)
}

const onPlay = () => {
  videoGrid.value?.playAll()
}

const onPause = () => {
  videoGrid.value?.pauseAll()
}
</script>
