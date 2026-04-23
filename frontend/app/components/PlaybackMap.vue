<script setup lang="ts">
const props = defineProps<{
    gnssTrail: GnssPoint[]
    currentPoint: GnssPoint | null
}>()

const MAP_PATH_UPDATE_INTERVAL_MS = 120

const containerRef = ref<HTMLElement | null>(null)
const loadError = ref('')
const is3D = ref(false)

let map: any = null
let polyline: any = null
let marker: any = null
let hasAutoFit = false
let convertedTrailPath: Array<[number, number]> = []
let processedTrailLength = 0
let pathFlushTimer: ReturnType<typeof setTimeout> | null = null
let lastPathFlushAt = 0
let markerRafId: number | null = null
let pendingMarkerPoint: GnssPoint | null = null
let currentHeading = 0

const hasError = computed(() => Boolean(loadError.value))
const followVehicle = ref(false)

function toggleFollow() {
    followVehicle.value = !followVehicle.value
    if (followVehicle.value && props.currentPoint && map) {
        map.setCenter(wgs84ToGcj02(props.currentPoint.longitude, props.currentPoint.latitude))
    }
}

function resetTrailCache() {
    convertedTrailPath = []
    processedTrailLength = 0
}

function syncConvertedTrail(trail: GnssPoint[]) {
    if (trail.length === 0) {
        resetTrailCache()
        return
    }

    if (trail.length < processedTrailLength) {
        resetTrailCache()
    }

    for (let i = processedTrailLength; i < trail.length; i += 1) {
        const point = trail[i]
        if (!point)
            continue
        convertedTrailPath.push(wgs84ToGcj02(point.longitude, point.latitude))
    }

    processedTrailLength = trail.length
}

function flushPath() {
    pathFlushTimer = null
    if (!polyline || !map)
        return

    polyline.setPath(convertedTrailPath)
    lastPathFlushAt = Date.now()

    if (!hasAutoFit && convertedTrailPath.length >= 3) {
        map.setFitView([polyline], false, [50, 50, 50, 50])
        hasAutoFit = true
    }
}

function schedulePathFlush() {
    if (pathFlushTimer)
        return
    const delay = Math.max(0, MAP_PATH_UPDATE_INTERVAL_MS - (Date.now() - lastPathFlushAt))
    pathFlushTimer = setTimeout(flushPath, delay)
}

function flushMarker() {
    markerRafId = null
    if (!marker || !pendingMarkerPoint)
        return

    const point = pendingMarkerPoint
    pendingMarkerPoint = null
    marker.setPosition(wgs84ToGcj02(point.longitude, point.latitude))
    currentHeading = Number.isFinite(point.heading) ? point.heading : 0
    marker.setAngle(currentHeading + (map?.getRotation?.() ?? 0))
    marker.show()

    if (followVehicle.value) {
        map.setCenter(wgs84ToGcj02(point.longitude, point.latitude))
    }
}

function scheduleMarkerFlush(point: GnssPoint) {
    pendingMarkerPoint = point
    if (markerRafId !== null)
        return
    markerRafId = requestAnimationFrame(flushMarker)
}

function toggleViewMode() {
    if (!map)
        return
    is3D.value = !is3D.value
    map.setPitch(is3D.value ? 60 : 0)
}

onMounted(async () => {
    try {
        const AMap = await useAmap() as any

        if (!containerRef.value) {
            throw new Error('Map container is unavailable.')
        }

        map = new AMap.Map(containerRef.value, {
            viewMode: '3D',
            pitch: 0,
            resizeEnable: true,
            zoom: 15,
            center: [116.397428, 39.90923],
        })

        if (AMap.ToolBar)
            map.addControl(new AMap.ToolBar())
        if (AMap.Scale)
            map.addControl(new AMap.Scale())

        // init polyline
        polyline = new AMap.Polyline({
            strokeColor: '#409eff',
            strokeWeight: 4,
            strokeOpacity: 0.9,
            lineJoin: 'round',
            lineCap: 'round',
        })
        map.add(polyline)

        // init marker
        const carSvg = [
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
        marker = new AMap.Marker({
            offset: new AMap.Pixel(-18, -18),
            content: carSvg,
            angle: 0,
        })
        map.add(marker)
        marker.hide()

        map.on('rotatechange', () => {
            if (!marker) return
            marker.setAngle(currentHeading + (map?.getRotation?.() ?? 0))
        })

        if (props.gnssTrail.length) {
            syncConvertedTrail(props.gnssTrail)
            flushPath()
        }
    }
    catch (error) {
        loadError.value = error instanceof Error ? error.message : '地图加载失败'
    }
})

watch(() => props.gnssTrail.length, () => {
    syncConvertedTrail(props.gnssTrail)
    if (props.gnssTrail.length === 0) {
        if (polyline) polyline.setPath([])
        resetTrailCache()
        hasAutoFit = false
        return
    }
    schedulePathFlush()
})

watch(() => props.currentPoint, (point) => {
    if (!marker || !point)
        return

    scheduleMarkerFlush(point)
})

function reset() {
    if (polyline)
        polyline.setPath([])
    if (marker) {
        marker.setAngle(0)
        marker.hide()
    }
    resetTrailCache()
    hasAutoFit = false
}

onBeforeUnmount(() => {
    if (pathFlushTimer) {
        clearTimeout(pathFlushTimer)
        pathFlushTimer = null
    }
    if (markerRafId !== null) {
        cancelAnimationFrame(markerRafId)
        markerRafId = null
    }
    map?.destroy?.()
    map = null
})

defineExpose({ reset })
</script>

<template>
    <div class="relative h-full min-h-0 w-full bg-[#e5eef7]">
        <div v-if="hasError" class="flex h-full items-center justify-center bg-[#fef3f2] p-6 text-center text-[#b42318]">
            <p>{{ loadError }}</p>
        </div>
        <div v-else ref="containerRef" class="h-full w-full" />

        <div v-if="!hasError" class="absolute right-3 top-3 z-10 flex items-center gap-3">
            <button
                class="flex items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-xs font-medium shadow-md backdrop-blur-sm transition-colors"
                :class="followVehicle ? 'bg-blue-500 text-white' : 'bg-white/90 text-gray-500 hover:text-gray-700'"
                @click="toggleFollow"
            >
                <svg xmlns="http://www.w3.org/2000/svg" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M12 2v4m0 12v4M2 12h4m12 0h4"/></svg>
                跟随
            </button>

            <div class="flex items-center gap-2 rounded-lg bg-white/90 px-3 py-1.5 shadow-md backdrop-blur-sm">
                <span class="text-xs font-medium" :class="is3D ? 'text-gray-400' : 'text-blue-600'">2D</span>
                <button
                    class="relative h-5 w-9 cursor-pointer rounded-full border-none transition-colors duration-200"
                    :class="is3D ? 'bg-blue-500' : 'bg-gray-300'"
                    @click="toggleViewMode"
                >
                    <span
                        class="absolute top-0.5 h-4 w-4 rounded-full bg-white shadow transition-transform duration-200"
                        :class="is3D ? 'left-0 translate-x-4' : 'left-0.5 translate-x-0'"
                    />
                </button>
                <span class="text-xs font-medium" :class="is3D ? 'text-blue-600' : 'text-gray-400'">3D</span>
            </div>
        </div>
    </div>
</template>
