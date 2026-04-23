<script setup lang="ts">
import { onBeforeUnmount, ref, watch } from 'vue'

const props = defineProps<{
    frameBuffer: ArrayBuffer | null
    position: string
    clickable?: boolean
    active?: boolean
}>()

const canvasRef = ref<HTMLCanvasElement | null>(null)
const THUMBNAIL_FPS_WORKER = 12
const THUMBNAIL_FPS_FALLBACK = 8

type DecodeResponseMessage
    = | {
        type: 'decoded'
        requestId: number
        bitmap: ImageBitmap
        width: number
        height: number
    }
    | {
        type: 'error'
        requestId: number
        reason: string
    }

const latestFrameBuffer = ref<ArrayBuffer | null>(null)
const isRendering = ref(false)
const usingWorkerDecoder = ref(false)

let renderRafId: number | null = null
let renderDelayTimer: ReturnType<typeof setTimeout> | null = null
let lastRenderedAt = 0
let decoderWorker: Worker | null = null
let decodeRequestSeq = 0
let pendingDecodeTask: {
    requestId: number
    resolve: (value: { bitmap: ImageBitmap, width: number, height: number }) => void
    reject: (reason?: unknown) => void
} | null = null

function initDecoderWorker() {
    if (typeof Worker === 'undefined')
        return

    try {
        decoderWorker = new Worker(new URL('../workers/thumbnailDecoder.worker.ts', import.meta.url), { type: 'module' })
        decoderWorker.onmessage = (event: MessageEvent<DecodeResponseMessage>) => {
            const payload = event.data
            if (!pendingDecodeTask)
                return
            if (!payload || payload.requestId !== pendingDecodeTask.requestId)
                return

            const currentTask = pendingDecodeTask
            pendingDecodeTask = null

            if (payload.type === 'decoded') {
                currentTask.resolve({
                    bitmap: payload.bitmap,
                    width: payload.width,
                    height: payload.height,
                })
            }
            else {
                currentTask.reject(new Error(payload.reason || 'worker decode failed'))
            }
        }

        decoderWorker.onerror = () => {
            if (pendingDecodeTask) {
                pendingDecodeTask.reject(new Error('worker error'))
                pendingDecodeTask = null
            }
            decoderWorker?.terminate()
            decoderWorker = null
            usingWorkerDecoder.value = false
        }

        usingWorkerDecoder.value = true
    }
    catch {
        decoderWorker = null
        usingWorkerDecoder.value = false
    }
}

async function decodeByMainThread(buffer: ArrayBuffer) {
    const bitmap = await createImageBitmap(new Blob([buffer]))
    return {
        bitmap,
        width: bitmap.width,
        height: bitmap.height,
    }
}

function decodeByWorker(buffer: ArrayBuffer) {
    return new Promise<{ bitmap: ImageBitmap, width: number, height: number }>((resolve, reject) => {
        if (!decoderWorker) {
            reject(new Error('worker unavailable'))
            return
        }

        if (pendingDecodeTask) {
            pendingDecodeTask.reject(new Error('decode superseded'))
            pendingDecodeTask = null
        }

        const requestId = ++decodeRequestSeq
        pendingDecodeTask = { requestId, resolve, reject }
        decoderWorker.postMessage({ type: 'decode', requestId, buffer }, [buffer])
    })
}

async function decodeFrame(buffer: ArrayBuffer) {
    if (usingWorkerDecoder.value && decoderWorker) {
        try {
            return await decodeByWorker(buffer)
        }
        catch {
            // worker path failed once: fallback to main thread for stability
            usingWorkerDecoder.value = false
            decoderWorker?.terminate()
            decoderWorker = null
        }
    }

    return decodeByMainThread(buffer)
}

async function flushLatestFrame() {
    if (isRendering.value || !latestFrameBuffer.value)
        return

    const canvas = canvasRef.value
    if (!canvas)
        return

    isRendering.value = true
    const buffer = latestFrameBuffer.value
    latestFrameBuffer.value = null

    try {
        const decoded = await decodeFrame(buffer)
        const bitmap = decoded.bitmap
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
        const scale = Math.min(w / decoded.width, h / decoded.height)
        const dw = decoded.width * scale
        const dh = decoded.height * scale
        ctx.drawImage(bitmap, (w - dw) / 2, (h - dh) / 2, dw, dh)
        bitmap.close()
        lastRenderedAt = performance.now()
    }
    catch {
    // ignore broken frame
    }
    finally {
        isRendering.value = false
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

    const targetFps = usingWorkerDecoder.value ? THUMBNAIL_FPS_WORKER : THUMBNAIL_FPS_FALLBACK
    const minInterval = 1000 / targetFps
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
    if (!buffer)
        return
    latestFrameBuffer.value = buffer
    scheduleRender()
})

onBeforeUnmount(() => {
    clearRenderSchedulers()
    if (pendingDecodeTask) {
        pendingDecodeTask.reject(new Error('component unmounted'))
        pendingDecodeTask = null
    }
    decoderWorker?.terminate()
    decoderWorker = null
})

initDecoderWorker()
</script>

<template>
    <div class="cam-thumb" :class="{ 'cam-thumb--active': !!frameBuffer, 'cam-thumb--clickable': clickable, 'cam-thumb--main': active }">
        <canvas v-if="frameBuffer" ref="canvasRef" class="cam-thumb__canvas" />
        <span v-else class="cam-thumb__label">{{ position }}</span>
    </div>
</template>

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

.cam-thumb--clickable {
  cursor: pointer;
  transition: transform 0.15s ease, border-color 0.15s ease;
}

.cam-thumb--clickable:hover {
  transform: scale(1.06);
  border-color: rgba(59, 130, 246, 0.5);
}

.cam-thumb--main {
  border-color: rgba(59, 130, 246, 0.8);
  box-shadow: 0 0 0 2px rgba(59, 130, 246, 0.25);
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
