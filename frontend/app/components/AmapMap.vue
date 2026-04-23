<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

interface AMapInstance {
    destroy?: () => void
    addControl?: (control: unknown) => void
}

const containerRef = ref<HTMLElement | null>(null)
const loadError = ref('')
let map: AMapInstance | null = null

const hasError = computed(() => Boolean(loadError.value))

onMounted(async () => {
    try {
        const AMap = await useAmap()

        if (!containerRef.value) {
            throw new Error('Map container is unavailable.')
        }

        map = new AMap.Map(containerRef.value, {
            viewMode: '2D',
            resizeEnable: true,
            zoomEnable: true,
            dragEnable: true,
            scrollWheel: true,
            doubleClickZoom: true,
            keyboardEnable: true,
            zoom: 11,
            center: [116.397428, 39.90923],
        })

        if (AMap.ToolBar) {
            map.addControl?.(new AMap.ToolBar())
        }

        if (AMap.Scale) {
            map.addControl?.(new AMap.Scale())
        }
    }
    catch (error) {
        loadError.value = error instanceof Error ? error.message : '地图加载失败，请稍后重试。'
    }
})

onBeforeUnmount(() => {
    map?.destroy?.()
    map = null
})
</script>

<template>
    <div class="relative h-full min-h-0 w-full bg-[#e5eef7]">
        <div v-if="hasError" class="flex h-full min-h-0 flex-col items-center justify-center gap-2 bg-[#fef3f2] p-6 text-center text-[#b42318]">
            <p>高德地图加载失败</p>
            <p class="text-sm text-[#7a271a]">
                {{ loadError }}
            </p>
        </div>
        <div v-else ref="containerRef" class="h-full w-full" />
    </div>
</template>
