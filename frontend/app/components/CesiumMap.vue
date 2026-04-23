<script setup lang="ts">
import {
    Cartesian3,
    Color,
    CallbackProperty,
    HeadingPitchRange,
    Math as CesiumMath,
    Transforms,
    HeadingPitchRoll,
    SceneMode,
    VerticalOrigin,
    HorizontalOrigin,
    type Viewer,
    type Entity,
} from 'cesium'
import type { GnssPoint } from '~/composables/usePlaybackWs'

const props = defineProps<{
    gnssTrail: GnssPoint[]
    currentPoint: GnssPoint | null
}>()

const containerRef = ref<HTMLElement | null>(null)
const loadError = ref('')
const hasError = computed(() => Boolean(loadError.value))
const followVehicle = ref(false)
const viewMode = ref<'3d' | '2d' | 'columbus'>('3d')

let viewer: Viewer | null = null
let destroyViewer: (() => void) | null = null
let trailEntity: Entity | null = null
let vehicleEntity: Entity | null = null
let trailPositions: Cartesian3[] = []
let processedTrailLength = 0
let hasAutoFit = false
let markerRafId: number | null = null
let pendingMarkerPoint: GnssPoint | null = null

const carSvgDataUri = (() => {
    const svg = [
        `<svg xmlns="http://www.w3.org/2000/svg" width="36" height="36" viewBox="0 0 36 36">`,
        `<defs><linearGradient id="cb" x1="0" y1="0" x2="0" y2="1">`,
        `<stop offset="0%" stop-color="#5ba3f5"/><stop offset="100%" stop-color="#2563eb"/></linearGradient>`,
        `<filter id="ds"><feDropShadow dx="0" dy="1" stdDeviation="1.2" flood-opacity=".35"/></filter></defs>`,
        `<g filter="url(#ds)">`,
        `<path d="M11 6 C11 3.5 25 3.5 25 6 L26 12 L26 28 C26 31 10 31 10 28 L10 12 Z" fill="url(#cb)" stroke="#1d4ed8" stroke-width=".8"/>`,
        `<path d="M12.5 8.5 L13.5 13 L22.5 13 L23.5 8.5 C23.5 7 12.5 7 12.5 8.5Z" fill="#bfdbfe" stroke="#93c5fd" stroke-width=".5" opacity=".9"/>`,
        `<rect x="13" y="24" width="10" height="3.5" rx="1.2" fill="#bfdbfe" opacity=".75"/>`,
        `<ellipse cx="13" cy="6.5" rx="1.5" ry="1" fill="#fde68a" opacity=".9"/>`,
        `<ellipse cx="23" cy="6.5" rx="1.5" ry="1" fill="#fde68a" opacity=".9"/>`,
        `<rect x="11.5" y="28.5" width="3" height="1.2" rx=".6" fill="#f87171"/>`,
        `<rect x="21.5" y="28.5" width="3" height="1.2" rx=".6" fill="#f87171"/>`,
        `<ellipse cx="9.5" cy="12" rx="1.5" ry="1" fill="#3b82f6" stroke="#1d4ed8" stroke-width=".4"/>`,
        `<ellipse cx="26.5" cy="12" rx="1.5" ry="1" fill="#3b82f6" stroke="#1d4ed8" stroke-width=".4"/>`,
        `<rect x="14" y="14.5" width="8" height="7" rx="1.5" fill="#3b82f6" opacity=".35"/>`,
        `</g></svg>`,
    ].join('')
    return `data:image/svg+xml;base64,${btoa(svg)}`
})()

const viewModeOptions = [
    { label: '3D', value: '3d' as const },
    { label: '2D', value: '2d' as const },
    { label: '2.5D', value: 'columbus' as const },
]

function resetTrailCache() {
    trailPositions = []
    processedTrailLength = 0
}

function syncTrailPositions(trail: GnssPoint[]) {
    if (trail.length === 0) {
        resetTrailCache()
        return
    }
    if (trail.length < processedTrailLength) {
        resetTrailCache()
    }
    for (let i = processedTrailLength; i < trail.length; i += 1) {
        const p = trail[i]
        if (!p) continue
        trailPositions.push(Cartesian3.fromDegrees(p.longitude, p.latitude, p.altitude || 0))
    }
    processedTrailLength = trail.length
}

function autoFitTrail() {
    if (hasAutoFit || !viewer || !trailEntity || trailPositions.length < 3) return
    viewer.zoomTo(trailEntity, new HeadingPitchRange(0, CesiumMath.toRadians(-45), 0))
    hasAutoFit = true
}

function flushMarker() {
    markerRafId = null
    if (!viewer || !vehicleEntity || !pendingMarkerPoint) return

    const p = pendingMarkerPoint
    pendingMarkerPoint = null
    const position = Cartesian3.fromDegrees(p.longitude, p.latitude, (p.altitude || 0) + 2)

    vehicleEntity.position = position as any
    const heading = CesiumMath.toRadians(Number.isFinite(p.heading) ? p.heading : 0)
    const hpr = new HeadingPitchRoll(heading, 0, 0)
    vehicleEntity.orientation = Transforms.headingPitchRollQuaternion(position, hpr) as any

    if (followVehicle.value) {
        viewer.trackedEntity = vehicleEntity
    }
}

function scheduleMarkerFlush(point: GnssPoint) {
    pendingMarkerPoint = point
    if (markerRafId !== null) return
    markerRafId = requestAnimationFrame(flushMarker)
}

function toggleFollow() {
    followVehicle.value = !followVehicle.value
    if (!viewer || !vehicleEntity) return
    if (followVehicle.value) {
        viewer.trackedEntity = vehicleEntity
    } else {
        viewer.trackedEntity = undefined
    }
}

function switchViewMode(mode: '3d' | '2d' | 'columbus') {
    viewMode.value = mode
    if (!viewer) return
    const modeMap = { '3d': SceneMode.SCENE3D, '2d': SceneMode.SCENE2D, 'columbus': SceneMode.COLUMBUS_VIEW }
    viewer.scene.mode = modeMap[mode]
}

onMounted(async () => {
    try {
        if (!containerRef.value) throw new Error('Map container is unavailable.')
        const result = await useCesiumViewer(containerRef.value)
        viewer = result.viewer
        destroyViewer = result.destroy

        trailEntity = viewer.entities.add({
            polyline: {
                positions: new CallbackProperty(() => trailPositions, false),
                width: 4,
                material: Color.fromCssColorString('#409eff'),
                clampToGround: false,
            },
        })

        vehicleEntity = viewer.entities.add({
            billboard: {
                image: carSvgDataUri,
                width: 36,
                height: 36,
                verticalOrigin: VerticalOrigin.CENTER,
                horizontalOrigin: HorizontalOrigin.CENTER,
            },
            position: Cartesian3.fromDegrees(0, 0, 0) as any,
        })

        if (props.gnssTrail.length) {
            syncTrailPositions(props.gnssTrail)
            autoFitTrail()
        }
    }
    catch (error) {
        loadError.value = error instanceof Error ? error.message : '地图加载失败'
    }
})

watch(() => props.gnssTrail.length, () => {
    syncTrailPositions(props.gnssTrail)
    if (props.gnssTrail.length === 0) {
        resetTrailCache()
        hasAutoFit = false
        return
    }
    autoFitTrail()
})

watch(() => props.currentPoint, (point) => {
    if (!point) return
    scheduleMarkerFlush(point)
})

function reset() {
    resetTrailCache()
    hasAutoFit = false
    if (vehicleEntity) {
        vehicleEntity.position = Cartesian3.fromDegrees(0, 0, 0) as any
    }
}

onBeforeUnmount(() => {
    if (markerRafId !== null) {
        cancelAnimationFrame(markerRafId)
        markerRafId = null
    }
    destroyViewer?.()
    viewer = null
})

defineExpose({ reset })
</script>

<template>
    <div class="relative h-full min-h-0 w-full bg-[#1b2838]">
        <div v-if="hasError" class="flex h-full items-center justify-center bg-[#fef3f2] p-6 text-center text-[#b42318]">
            <p>{{ loadError }}</p>
        </div>
        <div v-else ref="containerRef" class="cesium-container h-full w-full" />

        <div v-if="!hasError" class="absolute right-3 top-3 z-10 flex items-center gap-3">
            <button
                class="flex items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-xs font-medium shadow-md backdrop-blur-sm transition-colors"
                :class="followVehicle ? 'bg-blue-500 text-white' : 'bg-white/90 text-gray-500 hover:text-gray-700'"
                @click="toggleFollow"
            >
                <svg xmlns="http://www.w3.org/2000/svg" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M12 2v4m0 12v4M2 12h4m12 0h4"/></svg>
                跟随
            </button>

            <div class="flex items-center gap-1 rounded-lg bg-white/90 px-2 py-1 shadow-md backdrop-blur-sm">
                <button
                    v-for="opt in viewModeOptions"
                    :key="opt.value"
                    class="rounded-md px-2 py-1 text-xs font-medium transition-colors"
                    :class="viewMode === opt.value ? 'bg-blue-500 text-white' : 'text-gray-500 hover:text-gray-700'"
                    @click="switchViewMode(opt.value)"
                >
                    {{ opt.label }}
                </button>
            </div>
        </div>
    </div>
</template>

<style scoped>
.cesium-container :deep(.cesium-viewer-bottom) {
    display: none !important;
}
</style>
