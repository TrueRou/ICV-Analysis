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

      <el-button type="primary" :disabled="!canStart" @click="onStart">
        {{ isPlaying ? '停止' : '开始回放' }}
      </el-button>

      <!-- playback metadata -->
      <template v-if="playbackInfo">
        <span class="ml-2 rounded bg-gray-700 px-2 py-0.5 text-xs text-gray-200">
          {{ playbackInfo.cameraId }}
        </span>
        <span class="text-xs text-gray-400">
          {{ playbackInfo.totalFrames }} 帧 · {{ formatDuration(playbackInfo.durationMs) }}
        </span>
        <span
          class="rounded px-1.5 py-0.5 text-xs font-medium"
          :class="playbackInfo.hasGnss ? 'bg-green-900 text-green-300' : 'bg-yellow-900 text-yellow-300'"
        >
          {{ playbackInfo.hasGnss ? `GNSS (${playbackInfo.gnssCount})` : '无 GNSS' }}
        </span>
      </template>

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
          v-if="currentImageUrl"
          :src="currentImageUrl"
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

    <!-- GNSS start time selector dialog -->
    <el-dialog
      v-model="showGnssSelector"
      title="未匹配到 GNSS 数据"
      width="480px"
      :close-on-click-modal="false"
    >
      <p class="mb-4 text-sm text-gray-400">
        自动匹配未找到对应时间段的 GNSS 数据，请手动选择 GNSS 起始时间。
      </p>
      <el-select
        v-model="selectedGnssStartTime"
        placeholder="选择 GNSS 起始时间"
        filterable
        class="w-full"
        :loading="gnssTimestampsLoading"
      >
        <el-option
          v-for="ts in gnssTimestamps"
          :key="ts"
          :label="ts.replace('T', ' ')"
          :value="ts"
        />
      </el-select>
      <template v-if="gnssTimestamps.length === 0 && !gnssTimestampsLoading">
        <p class="mt-2 text-xs text-red-400">暂无可用的 GNSS 数据</p>
      </template>
      <template #footer>
        <el-button @click="showGnssSelector = false">取消</el-button>
        <el-button type="primary" :disabled="!selectedGnssStartTime" @click="onGnssStartTimeConfirm">
          使用此时间开始回放
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import PlaybackMap from '~/components/PlaybackMap.vue'

definePageMeta({ layout: false })

const {
  status: wsStatus,
  currentFrame,
  currentImageUrl,
  gnssTrail,
  errorMessage: wsError,
  playbackInfo,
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
const videoFiles = ref<VideoFile[]>([])
const videosLoading = ref(false)
const playbackMapRef = ref<InstanceType<typeof PlaybackMap> | null>(null)

const showGnssSelector = ref(false)
const gnssTimestamps = ref<string[]>([])
const selectedGnssStartTime = ref<string | null>(null)
const gnssTimestampsLoading = ref(false)

const { listGnssTimestamps } = useICVApi()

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

const config = useRuntimeConfig()

const formatDuration = (ms: number) => {
  const totalSec = Math.floor(ms / 1000)
  const min = Math.floor(totalSec / 60)
  const sec = totalSec % 60
  return min > 0 ? `${min}分${sec}秒` : `${sec}秒`
}

// --- actions ---
const onStart = () => {
  if (isPlaying.value) {
    stop()
    disconnect()
    playbackMapRef.value?.reset()
    return
  }

  if (selectedVideoId.value === null) return
  selectedGnssStartTime.value = null
  showGnssSelector.value = false
  playbackMapRef.value?.reset()
  connect()

  const videoId = selectedVideoId.value
  const waitAndStart = setInterval(() => {
    if (wsStatus.value === 'connected') {
      clearInterval(waitAndStart)
      startPlayback(videoId)
    }
  }, 100)

  setTimeout(() => clearInterval(waitAndStart), 5000)
}

// when playback starts and no GNSS matched, show the selector
watch(playbackInfo, async (info) => {
  if (info && !info.hasGnss) {
    showGnssSelector.value = true
    gnssTimestampsLoading.value = true
    try {
      gnssTimestamps.value = await listGnssTimestamps()
    } catch {
      gnssTimestamps.value = []
    } finally {
      gnssTimestampsLoading.value = false
    }
  } else {
    showGnssSelector.value = false
  }
})

const onGnssStartTimeConfirm = () => {
  if (!selectedVideoId.value || !selectedGnssStartTime.value) return
  showGnssSelector.value = false
  playbackMapRef.value?.reset()
  startPlayback(selectedVideoId.value, 10, selectedGnssStartTime.value)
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
  videosLoading.value = true
  try {
    const resp = await fetch(`${config.public.apiBase}/video/files`)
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
