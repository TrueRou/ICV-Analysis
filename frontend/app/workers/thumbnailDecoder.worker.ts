/// <reference lib="webworker" />

interface DecodeRequestMessage {
    type: 'decode'
    requestId: number
    buffer: ArrayBuffer
}

interface DecodeSuccessMessage {
    type: 'decoded'
    requestId: number
    bitmap: ImageBitmap
    width: number
    height: number
}

interface DecodeErrorMessage {
    type: 'error'
    requestId: number
    reason: string
}

const workerCtx: DedicatedWorkerGlobalScope = globalThis.self as unknown as DedicatedWorkerGlobalScope

workerCtx.onmessage = async (event: MessageEvent<DecodeRequestMessage>) => {
    const payload = event.data
    if (!payload || payload.type !== 'decode')
        return

    const { requestId, buffer } = payload

    if (typeof createImageBitmap !== 'function') {
        const unsupportedMessage: DecodeErrorMessage = {
            type: 'error',
            requestId,
            reason: 'createImageBitmap not supported in worker',
        }
        workerCtx.postMessage(unsupportedMessage)
        return
    }

    try {
        const bitmap = await createImageBitmap(new Blob([buffer]))
        const response: DecodeSuccessMessage = {
            type: 'decoded',
            requestId,
            bitmap,
            width: bitmap.width,
            height: bitmap.height,
        }
        workerCtx.postMessage(response, [bitmap])
    }
    catch (error) {
        const failure: DecodeErrorMessage = {
            type: 'error',
            requestId,
            reason: error instanceof Error ? error.message : 'decode failed',
        }
        workerCtx.postMessage(failure)
    }
}
