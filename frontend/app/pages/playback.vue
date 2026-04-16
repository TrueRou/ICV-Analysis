<template>
  <div class="flex h-screen w-screen flex-col overflow-hidden bg-gray-900">
    <!-- top bar -->
    <header class="flex h-14 shrink-0 items-center gap-3 border-b border-gray-700 bg-gray-800 px-4">
      <NuxtLink to="/" class="mr-2 text-sm text-gray-400 hover:text-white">← 首页</NuxtLink>

      <el-select
        v-model="selectedVideoId"
        placeholder="选择视频文件"
        class="w-72"
        :loading="videosLoading"
        filterable
      >
        <el-option
          v-for="v in videoFiles"
          :key="v.id"
          :label="v.fileName"
          :value="v.id"
        >
          <span>{{ v.fileName }}</span>
          <span class="ml-2 text-xs text-gray-400">{{ formatFileSize(v.fileSize) }}</span>
        </el-option>
      </el-select>

      <el-input-number v-model="fps" :min="1" :max="30" :step="1" controls-position="right" class="w-24!" />
      <span class="text-xs text-gray-400">FPS</span>

      <el-button type="primary" :disabled="!canStart" @click="onStart">
        {{ isPlaying ? '停止' : '开始回放' }}
      </el-button>

      <div class="ml-auto flex items-center gap-2">
        <span v-if="wsStatus === 'connected'" class="h-2 w-2 rounded-full bg-green-400" />
        <span v-else-if="wsStatus === 'connecting'" class="h-2 w-2 rounded-full bg-yellow-400" />
        <span v-else class="h-2 w-2 rounded-full bg-gray-500" />
        <span class="text-xs text-gray-400">{{ statusText }}</span>
      </div>
    </header>

    <!-- main area -->
    <div class="flex min-h-0 flex-1">
      <!-- frame display -->
      <div class="flex flex-1 items-center justify-center bg-black">
        <img
          v-if="displayedImageSrc"
          :src="displayedImageSrc"
          class="max-h-full max-w-full object-contain"
          alt="playback frame"
        />
        <div v-else class="text-center text-gray-500">
          <p class="text-lg">{{ isFinished ? '回放已结束' : '等待回放...' }}</p>
          <p v-if="wsError" class="mt-2 text-sm text-red-400">{{ wsError }}</p>
        </div>
      </div>

      <!-- map -->
      <div class="w-[40%] shrink-0 border-l border-gray-700">
        <PlaybackMap
          ref="playbackMapRef"
          :gnss-trail="gnssTrail"
          :current-point="currentGnssPoint"
        />
      </div>
    </div>

    <!-- bottom timeline -->
    <footer class="flex h-14 shrink-0 items-center gap-3 border-t border-gray-700 bg-gray-800 px-4">
      <button
        class="flex h-8 w-8 items-center justify-center rounded bg-white/10 text-white"
        :disabled="!isPlaying"
        @click="onTogglePlay"
      >
        {{ isPaused ? '▶' : '⏸' }}
      </button>

      <el-slider
        :model-value="currentFrame?.frameIndex ?? 0"
        :max="(currentFrame?.totalFrames ?? 1) - 1"
        :show-tooltip="false"
        class="flex-1"
        @change="onSeek"
      />

      <span class="min-w-24 text-right text-xs text-gray-300">{{ progressText }}</span>
      <span class="min-w-20 text-right text-xs text-gray-400">{{ timestampText }}</span>
    </footer>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import PlaybackMap from '~/components/PlaybackMap.vue'

definePageMeta({ layout: false })

const {
  status: wsStatus,
  currentFrame,
  gnssTrail,
  errorMessage: wsError,
  connect,
  disconnect,
  startPlayback,
  pause,
  resume,
  stop,
  seek,
} = usePlaybackWs()

// --- state ---
interface VideoFile {
  id: number
  fileName: string
  fileSize: number
  uploadTime: string
}

const selectedVideoId = ref<number | null>(null)
const fps = ref(10)
const videoFiles = ref<VideoFile[]>([])
const videosLoading = ref(false)
const displayedImageSrc = ref('')
const playbackMapRef = ref<InstanceType<typeof PlaybackMap> | null>(null)

const isPlaying = computed(() =>
  currentFrame.value?.state === 'playing' || currentFrame.value?.state === 'paused',
)
const isPaused = computed(() => currentFrame.value?.state === 'paused')
const isFinished = computed(() => currentFrame.value?.state === 'finished')

const canStart = computed(() => selectedVideoId.value !== null)

const statusText = computed(() => {
  if (wsError.value) return wsError.value
  if (isFinished.value) return '回放完成'
  switch (wsStatus.value) {
    case 'connected': return '已连接'
    case 'connecting': return '连接中...'
    default: return '未连接'
  }
})

const config = useRuntimeConfig()
const currentImageUrl = computed(() => {
  if (!currentFrame.value?.imageUrl) return ''
  return `${config.public.apiBase}/video/frames/image/${currentFrame.value.imageUrl}`
})

const currentGnssPoint = computed(() => currentFrame.value?.gnss ?? null)

const progressText = computed(() => {
  if (!currentFrame.value) return ''
  const { frameIndex, totalFrames } = currentFrame.value
  return `${frameIndex + 1} / ${totalFrames}`
})

const timestampText = computed(() => {
  if (!currentFrame.value) return ''
  return new Date(currentFrame.value.timestamp).toLocaleTimeString()
})

// --- image preloading ---
const preloadImage = (url: string) => {
  const img = new Image()
  img.onload = () => { displayedImageSrc.value = url }
  img.onerror = () => { displayedImageSrc.value = url }
  img.src = url
}

// watch image URL changes
let lastImageUrl = ''
const checkImageUpdate = () => {
  const url = currentImageUrl.value
  if (url && url !== lastImageUrl) {
    lastImageUrl = url
    preloadImage(url)
  }
  requestAnimationFrame(checkImageUpdate)
}

// --- actions ---
const onStart = () => {
  if (isPlaying.value) {
    stop()
    disconnect()
    displayedImageSrc.value = ''
    playbackMapRef.value?.reset()
    return
  }

  if (selectedVideoId.value === null) return
  playbackMapRef.value?.reset()
  displayedImageSrc.value = ''
  connect()

  const videoId = selectedVideoId.value
  const targetFps = fps.value
  const waitAndStart = setInterval(() => {
    if (wsStatus.value === 'connected') {
      clearInterval(waitAndStart)
      startPlayback(videoId, targetFps)
    }
  }, 100)

  setTimeout(() => clearInterval(waitAndStart), 5000)
}

const formatFileSize = (bytes: number) => {
  if (bytes < 1024) return `${bytes} B`
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

const onTogglePlay = () => {
  if (isPaused.value) resume()
  else pause()
}

const onSeek = (val: number | number[]) => {
  const frame = Array.isArray(val) ? (val[0] ?? 0) : val
  seek(frame)
}

// --- lifecycle ---
onMounted(async () => {
  requestAnimationFrame(checkImageUpdate)
  videosLoading.value = true
  try {
    const resp = await fetch(`${config.public.apiBase}/api/v1/files`)
    const json = await resp.json()
    if (json.success && Array.isArray(json.data)) {
      videoFiles.value = json.data
    }
  }
  catch {
    // file list endpoint may not be available
  }
  finally {
    videosLoading.value = false
  }
})

onBeforeUnmount(() => {
  stop()
  disconnect()
})
</script>
