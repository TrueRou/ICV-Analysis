<script setup lang="ts">
const monitor = useMonitorLive('playback')

const currentPointLabel = computed(() =>
    monitor.currentPoint.value
        ? monitor.formatClock(monitor.currentPoint.value.timestamp)
        : '--',
)

const isVideoPlaying = computed(() =>
    monitor.videoPlaybackState.value === 'playing' || monitor.videoPlaybackState.value === 'paused',
)

const isVideoPaused = computed(() => monitor.videoPlaybackState.value === 'paused')
const hasVideoFrame = computed(() => !!monitor.currentFrameBuffer.value)

const frameCanvasRef = ref<HTMLCanvasElement | null>(null)
const latestFrameBuffer = ref<ArrayBuffer | null>(null)
const isRenderingFrame = ref(false)
const MAIN_VIDEO_FPS = 24

let renderRafId: number | null = null
let renderDelayTimer: ReturnType<typeof setTimeout> | null = null
let lastFrameRenderedAt = 0

const VARIANT_OPTIONS = [
    { label: '原始', value: 'main' },
    { label: '毫米波', value: 'mmwave' },
    { label: '激光', value: 'laser' },
] as const

const videoGnssMatched = computed(() => {
    const info = monitor.videoPlaybackInfo.value
    if (!info)
        return null
    return info.hasGnss
})

function onVideoStart() {
    if (isVideoPlaying.value) {
        monitor.stopVideoPlayback()
        return
    }
    if (monitor.selectedVideoId.value === null)
        return
    monitor.startVideoPlayback(monitor.selectedVideoId.value)
}

function onVideoSeek(val: number | number[]) {
    const frame = Array.isArray(val) ? (val[0] ?? 0) : val
    monitor.seekVideoFrame(frame)
}

function clearCanvas() {
    const canvas = frameCanvasRef.value
    if (!canvas)
        return
    const ctx = canvas.getContext('2d')
    if (!ctx)
        return
    ctx.clearRect(0, 0, canvas.width, canvas.height)
}

function drawContain(source: CanvasImageSource, sourceWidth: number, sourceHeight: number) {
    const canvas = frameCanvasRef.value
    if (!canvas || sourceWidth <= 0 || sourceHeight <= 0)
        return

    const cssWidth = Math.max(1, Math.floor(canvas.clientWidth || sourceWidth))
    const cssHeight = Math.max(1, Math.floor(canvas.clientHeight || sourceHeight))

    if (canvas.width !== cssWidth || canvas.height !== cssHeight) {
        canvas.width = cssWidth
        canvas.height = cssHeight
    }

    const ctx = canvas.getContext('2d')
    if (!ctx)
        return

    ctx.clearRect(0, 0, canvas.width, canvas.height)

    const scale = Math.min(canvas.width / sourceWidth, canvas.height / sourceHeight)
    const drawWidth = sourceWidth * scale
    const drawHeight = sourceHeight * scale
    const offsetX = (canvas.width - drawWidth) / 2
    const offsetY = (canvas.height - drawHeight) / 2

    ctx.drawImage(source, offsetX, offsetY, drawWidth, drawHeight)
}

function toDataUrl(buffer: ArrayBuffer, mimeType = 'image/jpeg') {
    let binary = ''
    const bytes = new Uint8Array(buffer)
    for (let i = 0; i < bytes.length; i += 1) {
        binary += String.fromCharCode(bytes[i] ?? 0)
    }
    return `data:${mimeType};base64,${btoa(binary)}`
}

async function renderBufferToCanvas(buffer: ArrayBuffer) {
    if (typeof createImageBitmap === 'function') {
        const bitmap = await createImageBitmap(new Blob([buffer]))
        try {
            drawContain(bitmap, bitmap.width, bitmap.height)
        }
        finally {
            bitmap.close()
        }
        return
    }

    await new Promise<void>((resolve, reject) => {
        const img = new Image()
        img.onload = () => {
            drawContain(img, img.naturalWidth, img.naturalHeight)
            resolve()
        }
        img.onerror = () => reject(new Error('fallback decode failed'))
        img.src = toDataUrl(buffer)
    })
}

async function flushLatestFrame() {
    if (isRenderingFrame.value || !latestFrameBuffer.value)
        return

    isRenderingFrame.value = true
    const next = latestFrameBuffer.value
    latestFrameBuffer.value = null

    try {
        await renderBufferToCanvas(next)
        lastFrameRenderedAt = performance.now()
    }
    catch {
    // ignore broken frames
    }
    finally {
        isRenderingFrame.value = false
        if (latestFrameBuffer.value) {
            scheduleRender()
        }
    }
}

function scheduleRender() {
    if (renderRafId !== null || renderDelayTimer)
        return
    if (!latestFrameBuffer.value)
        return

    const minInterval = 1000 / MAIN_VIDEO_FPS
    const waitMs = Math.max(0, minInterval - (performance.now() - lastFrameRenderedAt))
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

watch(() => monitor.currentFrameBuffer.value, (buffer) => {
    if (!buffer)
        return
    latestFrameBuffer.value = buffer
    scheduleRender()
})

watch(() => monitor.showVideo.value, async (visible) => {
    if (visible && monitor.currentFrameBuffer.value) {
        await nextTick()
        latestFrameBuffer.value = monitor.currentFrameBuffer.value
        scheduleRender()
    }
})

onBeforeUnmount(() => {
    clearRenderSchedulers()
    latestFrameBuffer.value = null
    clearCanvas()
})

function formatFileSize(bytes: number) {
    if (bytes < 1024)
        return `${bytes} B`
    if (bytes < 1024 * 1024)
        return `${(bytes / 1024).toFixed(1)} KB`
    return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

function formatDuration(ms: number) {
    const totalSec = Math.floor(ms / 1000)
    const min = Math.floor(totalSec / 60)
    const sec = totalSec % 60
    return min > 0 ? `${min}分${sec}秒` : `${sec}秒`
}
</script>

<template>
    <div class="workspace">
        <div class="workspace__frame">
            <aside class="workspace__left">
                <ControlPanel
                    :frame-buffers="monitor.surroundFrameBuffers"
                    :main-position="monitor.mainPosition.value"
                    @switch-camera="monitor.switchCamera"
                />

                <div class="workspace__left-scroll" />
            </aside>

            <main class="workspace__right">
                <header class="map-header">
                    <div>
                        <h1>地图监控与轨迹展示工作台</h1>
                    </div>

                    <div class="map-header__actions">
                        <span class="map-pill">{{ currentPointLabel }}</span>
                    </div>
                </header>

                <section class="map-stats">
                    <article v-for="item in monitor.stats.value" :key="item.label" class="map-stat">
                        <span>{{ item.label }}</span>
                        <strong>{{ item.value }}</strong>
                    </article>
                </section>

                <section class="main-stage" :class="{ 'main-stage--split': monitor.showVideo.value }">
                    <!-- Video frame area (left when video is on) -->
                    <div v-if="monitor.showVideo.value" class="video-area">
                        <div class="video-area__toolbar">
                            <el-select
                                v-model="monitor.selectedVideoId.value"
                                placeholder="选择视频文件"
                                class="video-area__select"
                                :loading="monitor.videosLoading.value"
                                filterable
                            >
                                <el-option
                                    v-for="v in monitor.frontVideoFiles.value"
                                    :key="v.id"
                                    :label="v.fileName"
                                    :value="v.id"
                                >
                                    <span>{{ v.fileName }}</span>
                                    <span class="ml-2 text-xs text-gray-400">{{ formatFileSize(v.fileSize) }}</span>
                                </el-option>
                            </el-select>

                            <el-button
                                type="primary"
                                :disabled="monitor.selectedVideoId.value === null"
                                @click="onVideoStart"
                            >
                                {{ isVideoPlaying ? '停止' : '开始回放' }}
                            </el-button>

                            <button
                                v-if="isVideoPlaying"
                                class="video-area__pause-btn"
                                @click="monitor.toggleVideoPause()"
                            >
                                {{ isVideoPaused ? '▶' : '⏸' }}
                            </button>

                            <div v-if="isVideoPlaying" class="variant-switcher">
                                <button
                                    v-for="opt in VARIANT_OPTIONS"
                                    :key="opt.value"
                                    class="variant-switcher__btn"
                                    :class="{ 'variant-switcher__btn--active': monitor.currentVariant.value === opt.value }"
                                    @click="monitor.switchVariant(opt.value)"
                                >
                                    {{ opt.label }}
                                </button>
                            </div>

                            <div class="video-area__meta">
                                <template v-if="monitor.videoPlaybackInfo.value">
                                    <span class="video-area__badge">{{ monitor.videoPlaybackInfo.value.cameraId }}</span>
                                    <span class="video-area__info">
                                        {{ monitor.videoPlaybackInfo.value.totalFrames }} 帧 · {{ formatDuration(monitor.videoPlaybackInfo.value.durationMs) }}
                                    </span>
                                    <span
                                        class="video-area__gnss-tag"
                                        :class="monitor.videoPlaybackInfo.value.hasGnss ? 'video-area__gnss-tag--ok' : 'video-area__gnss-tag--warn'"
                                    >
                                        {{ monitor.videoPlaybackInfo.value.hasGnss ? `GNSS (${monitor.videoPlaybackInfo.value.gnssCount})` : '无 GNSS' }}
                                    </span>
                                </template>
                                <span v-if="monitor.wsError.value" class="video-area__error">{{ monitor.wsError.value }}</span>
                            </div>
                        </div>

                        <div class="video-area__frame">
                            <canvas
                                v-if="hasVideoFrame"
                                ref="frameCanvasRef"
                                class="video-area__canvas"
                            />
                            <div v-else class="video-area__placeholder">
                                <p>{{ monitor.videoPlaybackState.value === 'finished' ? '回放已结束' : '选择视频文件后开始回放' }}</p>
                                <p v-if="monitor.wsError.value" class="video-area__placeholder-error">
                                    {{ monitor.wsError.value }}
                                </p>
                            </div>
                        </div>

                        <div v-if="isVideoPlaying" class="video-area__timeline">
                            <button class="video-area__pause-btn" @click="monitor.toggleVideoPause()">
                                {{ isVideoPaused ? '▶' : '⏸' }}
                            </button>
                            <el-slider
                                :model-value="monitor.currentVideoFrame.value?.frameIndex ?? 0"
                                :max="(monitor.currentVideoFrame.value?.totalFrames ?? 1) - 1"
                                :show-tooltip="false"
                                class="video-area__slider"
                                @input="onVideoSeek"
                            />
                            <span class="video-area__progress">{{ monitor.videoFrameProgress.value }}</span>
                        </div>
                    </div>

                    <!-- Map area (full width when no video, right side when video is on) -->
                    <div class="map-area">
                        <PlaybackMap
                            :gnss-trail="monitor.videoGnssTrail.value"
                            :current-point="monitor.currentVideoGnssPoint.value"
                        />

                        <div class="legend-card">
                            <template v-if="monitor.showVideo.value">
                                <span><i class="dot dot--video" /> 视频位置</span>
                            </template>
                            <span><i class="line" /> 历史轨迹</span>
                        </div>
                    </div>
                </section>
            </main>
        </div>

        <!-- GNSS start time selector dialog -->
        <el-dialog
            v-model="monitor.showGnssSelector.value"
            title="未匹配到 GNSS 数据"
            width="480px"
            :close-on-click-modal="false"
        >
            <p class="mb-4 text-sm text-gray-400">
                自动匹配未找到对应时间段的 GNSS 数据，请手动选择 GNSS 起始时间。
            </p>
            <el-select
                v-model="monitor.selectedGnssStartTime.value"
                placeholder="选择 GNSS 起始时间"
                filterable
                class="w-full"
                :loading="monitor.gnssTimestampsLoading.value"
            >
                <el-option
                    v-for="ts in monitor.gnssTimestamps.value"
                    :key="ts"
                    :label="ts.replace('T', ' ')"
                    :value="ts"
                />
            </el-select>
            <template v-if="monitor.gnssTimestamps.value.length === 0 && !monitor.gnssTimestampsLoading.value">
                <p class="mt-2 text-xs text-red-400">
                    暂无可用的 GNSS 数据
                </p>
            </template>
            <template #footer>
                <el-button @click="monitor.showGnssSelector.value = false">
                    取消
                </el-button>
                <el-button type="primary" :disabled="!monitor.selectedGnssStartTime.value" @click="monitor.confirmGnssStartTime()">
                    使用此时间开始回放
                </el-button>
            </template>
        </el-dialog>
    </div>
</template>

<style scoped>
:global(body) {
  margin: 0;
  font-family: "Microsoft YaHei", "PingFang SC", sans-serif;
  background: #f3f4ef;
  color: #111827;
}

:global(*) {
  box-sizing: border-box;
}

.workspace {
  height: 100vh;
  padding: 8px;
  overflow: hidden;
  background:
    radial-gradient(circle at top left, rgba(15, 23, 42, 0.04), transparent 18%),
    #f3f4ef;
}

.workspace__frame {
  display: grid;
  grid-template-columns: 360px minmax(0, 1fr);
  height: calc(100vh - 16px);
  border-radius: 24px;
  overflow: hidden;
  border: 1px solid #d6d3d1;
  background: #fffdfa;
  box-shadow: 0 24px 60px rgba(15, 23, 42, 0.08);
}

.workspace__left {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 12px;
  background: linear-gradient(180deg, #fffef8, #fbfaf4);
  border-right: 1px solid #e7e5e4;
  overflow: hidden;
}

.workspace__left-scroll {
  min-height: 0;
  flex: 1;
  overflow-y: auto;
  padding-right: 2px;
}

.workspace__right {
  display: grid;
  grid-template-rows: auto auto minmax(0, 1fr);
  gap: 10px;
  padding: 14px;
  background: #0a0a0a;
  min-height: 0;
  overflow: hidden;
}

.map-header {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: center;
  color: #fafaf9;
}

.map-header h1 {
  margin: 0;
  font-size: 26px;
  font-weight: 700;
}

.map-header__actions {
  display: flex;
  flex-direction: column;
  gap: 10px;
  align-items: flex-end;
}

.map-pill {
  display: inline-flex;
  align-items: center;
  padding: 8px 14px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.08);
  color: #e7e5e4;
  font-size: 13px;
}

.map-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}

.map-stat {
  display: flex;
  flex-direction: column;
  gap: 6px;
  padding: 12px 14px;
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.08);
  color: #fafaf9;
  min-height: 76px;
}

.map-stat span { font-size: 12px; color: #cbd5e1; }
.map-stat strong { font-size: 20px; }

.main-stage {
  position: relative;
  min-height: 0;
  height: 100%;
  border-radius: 24px;
  overflow: hidden;
  border: 1px solid rgba(255, 255, 255, 0.08);
}

.main-stage--split {
  display: flex;
}

.video-area {
  display: flex;
  flex-direction: column;
  width: 60%;
  flex-shrink: 0;
  background: #000;
  border-right: 1px solid rgba(255, 255, 255, 0.08);
}

.video-area__toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  background: rgba(255, 255, 255, 0.06);
  flex-wrap: wrap;
}

.video-area__select {
  width: 220px;
}

.video-area__meta {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

.video-area__badge {
  padding: 2px 8px;
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.12);
  font-size: 12px;
  color: #e2e8f0;
}

.video-area__info {
  font-size: 12px;
  color: #94a3b8;
}

.video-area__gnss-tag {
  padding: 2px 8px;
  border-radius: 6px;
  font-size: 12px;
  font-weight: 500;
}

.video-area__gnss-tag--ok {
  background: rgba(34, 197, 94, 0.15);
  color: #86efac;
}

.video-area__gnss-tag--warn {
  background: rgba(234, 179, 8, 0.15);
  color: #fde047;
}

.video-area__error {
  font-size: 12px;
  color: #f87171;
}

.video-area__pause-btn {
  display: flex;
  height: 32px;
  width: 32px;
  align-items: center;
  justify-content: center;
  border: 0;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.1);
  color: #fff;
  cursor: pointer;
  flex-shrink: 0;
}

.variant-switcher {
  display: flex;
  gap: 2px;
  padding: 2px;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.08);
}

.variant-switcher__btn {
  padding: 4px 10px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: #94a3b8;
  font-size: 12px;
  cursor: pointer;
  transition: background 0.15s, color 0.15s;
}

.variant-switcher__btn:hover {
  color: #e2e8f0;
}

.variant-switcher__btn--active {
  background: rgba(255, 255, 255, 0.15);
  color: #fff;
}

.video-area__frame {
  flex: 1;
  min-height: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #000;
}

.video-area__canvas {
  width: 100%;
  height: 100%;
  display: block;
}

.video-area__placeholder {
  text-align: center;
  color: #6b7280;
  font-size: 14px;
}

.video-area__placeholder p {
  margin: 0;
}

.video-area__placeholder-error {
  margin-top: 8px !important;
  color: #f87171;
  font-size: 13px;
}

.video-area__timeline {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 14px;
  background: rgba(255, 255, 255, 0.06);
}

.video-area__slider {
  flex: 1;
  min-width: 0;
}

.video-area__progress {
  font-size: 12px;
  color: #cbd5e1;
  white-space: nowrap;
  min-width: 80px;
  text-align: right;
}

.map-area {
  position: relative;
  flex: 1;
  min-height: 0;
  min-width: 0;
}

.legend-card {
  position: absolute;
  top: 18px;
  left: 18px;
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
  padding: 12px 14px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.68);
  color: #f8fafc;
  backdrop-filter: blur(10px);
  z-index: 2;
}

.legend-card span {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
}

.dot { width: 10px; height: 10px; border-radius: 999px; }
.dot--blue { background: #2563eb; }
.dot--video { background: #409eff; }
.line { width: 18px; height: 3px; border-radius: 999px; background: #93c5fd; }

@media (max-width: 1400px) {
  .workspace__frame {
    grid-template-columns: 320px minmax(0, 1fr);
  }
}

@media (max-width: 1080px) {
  .workspace__frame {
    grid-template-columns: 1fr;
    height: auto;
  }

  .workspace__left {
    border-right: 0;
    border-bottom: 1px solid #e7e5e4;
  }

  .map-header,
  .map-header__actions {
    align-items: flex-start;
  }

  .map-stats {
    grid-template-columns: 1fr;
  }

  .workspace {
    height: auto;
    overflow: auto;
  }

  .main-stage--split {
    flex-direction: column;
  }

  .video-area {
    width: 100%;
    height: 300px;
    border-right: 0;
    border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  }
}
</style>
