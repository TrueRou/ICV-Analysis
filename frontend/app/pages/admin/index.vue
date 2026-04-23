<script setup lang="ts">
import { BarChart, LineChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { use } from 'echarts/core'
import { CanvasRenderer } from 'echarts/renderers'
import { ElMessage } from 'element-plus'
import { computed, onMounted, reactive, ref } from 'vue'
import VChart from 'vue-echarts'
import { useICVApi } from '~/composables/useICVApi'
import { formatDateTime, toDate } from '~/utils/datetime'

use([CanvasRenderer, LineChart, BarChart, TooltipComponent, LegendComponent, GridComponent])

definePageMeta({
    layout: 'admin',
})

const api = useICVApi()
const SAMPLE_SIZE = 1000

const loading = ref(false)
const stats = reactive({
    scanTotal: 0,
    gnssTotal: 0,
    recentPoints: 0,
    mmwaveObjects: 0,
})

const mmwaveTrend = ref<Array<{ time: string, objects: number, avgSpeed: number }>>([])
const gnssTrend = ref<Array<{ time: string, speedKmh: number, altitude: number, satellites: number, quality: number }>>([])

const mmwaveOption = computed(() => ({
    tooltip: { trigger: 'axis' },
    legend: { data: ['目标数', '平均相对速度'] },
    grid: { left: 48, right: 24, top: 36, bottom: 48 },
    xAxis: {
        type: 'category',
        data: mmwaveTrend.value.map(item => item.time),
        axisLabel: { rotate: 30 },
    },
    yAxis: [
        { type: 'value', name: '目标数' },
        { type: 'value', name: 'm/s' },
    ],
    series: [
        {
            name: '目标数',
            type: 'bar',
            data: mmwaveTrend.value.map(item => item.objects),
            itemStyle: { color: '#409eff' },
        },
        {
            name: '平均相对速度',
            type: 'line',
            yAxisIndex: 1,
            smooth: true,
            data: mmwaveTrend.value.map(item => item.avgSpeed),
            itemStyle: { color: '#67c23a' },
        },
    ],
}))

const gnssMotionOption = computed(() => ({
    tooltip: { trigger: 'axis' },
    legend: { data: ['速度(km/h)', '海拔(m)'] },
    grid: { left: 48, right: 24, top: 36, bottom: 48 },
    xAxis: {
        type: 'category',
        data: gnssTrend.value.map(item => item.time),
        axisLabel: { rotate: 30 },
    },
    yAxis: [
        { type: 'value', name: 'km/h' },
        { type: 'value', name: 'm' },
    ],
    series: [
        {
            name: '速度(km/h)',
            type: 'line',
            smooth: true,
            data: gnssTrend.value.map(item => item.speedKmh),
            itemStyle: { color: '#e6a23c' },
        },
        {
            name: '海拔(m)',
            type: 'line',
            yAxisIndex: 1,
            smooth: true,
            data: gnssTrend.value.map(item => item.altitude),
            itemStyle: { color: '#909399' },
        },
    ],
}))

const gnssQualityOption = computed(() => ({
    tooltip: { trigger: 'axis' },
    legend: { data: ['卫星总数', '定位状态'] },
    grid: { left: 48, right: 24, top: 36, bottom: 48 },
    xAxis: {
        type: 'category',
        data: gnssTrend.value.map(item => item.time),
        axisLabel: { rotate: 30 },
    },
    yAxis: [
        { type: 'value', name: '颗' },
        { type: 'value', name: '状态值' },
    ],
    series: [
        {
            name: '卫星总数',
            type: 'bar',
            data: gnssTrend.value.map(item => item.satellites),
            itemStyle: { color: '#5cb87a' },
        },
        {
            name: '定位状态',
            type: 'line',
            yAxisIndex: 1,
            smooth: true,
            data: gnssTrend.value.map(item => item.quality),
            itemStyle: { color: '#f56c6c' },
        },
    ],
}))

function formatTrendTime(value: unknown) {
    const text = formatDateTime(value)
    return text === '-' ? '-' : text.slice(5)
}

function parseGnssQuality(status: unknown) {
    const numeric = Number(status)
    if (!Number.isFinite(numeric)) {
        return 0
    }
    return (numeric >> 4) & 0x0F
}

function pickRandomPage(total: number, pageSize: number) {
    if (!total || total <= pageSize) {
        return 1
    }
    const pages = Math.ceil(total / pageSize)
    return Math.floor(Math.random() * pages) + 1
}

async function buildMmwaveTrend() {
    const mmwaveScans = await api.listMillimeterWaveScans({ page: 1, pageSize: 1 })
    const latestScan = mmwaveScans.items?.[0]
    if (!latestScan?.id) {
        mmwaveTrend.value = []
        stats.mmwaveObjects = 0
        return
    }

    const countResult = await api.listMillimeterWaveFrames({ scanId: latestScan.id, page: 1, pageSize: 1 })
    const frameTotal = countResult.total || 0
    const frameSampleSize = Math.min(SAMPLE_SIZE, Math.max(frameTotal, 1))
    const randomPage = pickRandomPage(frameTotal, frameSampleSize)
    const frames = await api.listMillimeterWaveFrames({
        scanId: latestScan.id,
        page: randomPage,
        pageSize: frameSampleSize,
    })
    const records = frames.items || []
    stats.mmwaveObjects = frames.total || records.length

    const bucket = new Map<number, { time: string, objects: number, speedSum: number }>()
    for (const item of records) {
        const key = Number(item.measCounter)
        const speed = Math.sqrt(Number(item.vrelLong || 0) ** 2 + Number(item.vrelLat || 0) ** 2)
        const existing = bucket.get(key)
        if (existing) {
            existing.objects += 1
            existing.speedSum += speed
            continue
        }
        bucket.set(key, {
            time: formatTrendTime(item.timestamp),
            objects: 1,
            speedSum: speed,
        })
    }

    mmwaveTrend.value = [...bucket.entries()]
        .sort((a, b) => a[0] - b[0])
        .slice(-40)
        .map(([, value]) => ({
            time: value.time,
            objects: value.objects,
            avgSpeed: Number((value.speedSum / value.objects).toFixed(2)),
        }))
}

async function buildGnssTrend(gnssTotal: number) {
    const gnssSampleSize = Math.min(SAMPLE_SIZE, Math.max(gnssTotal, 1))
    const randomPage = pickRandomPage(gnssTotal, gnssSampleSize)
    const gnss = await api.listGnssDataPaged({ page: randomPage, pageSize: gnssSampleSize })
    const items = (gnss.items || [])
        .slice()
        .sort((a, b) => {
            const left = toDate(a.timestamp || a.createdAt)?.getTime() || 0
            const right = toDate(b.timestamp || b.createdAt)?.getTime() || 0
            return left - right
        })

    gnssTrend.value = items.map((item) => {
        const speedMs = Number(item.v || 0)
        return {
            time: formatTrendTime(item.timestamp || item.createdAt),
            speedKmh: Number((speedMs * 3.6).toFixed(2)),
            altitude: Number(item.altitude || 0),
            satellites: Number(item.nsv1 || 0) + Number(item.nsv2 || 0),
            quality: parseGnssQuality(item.status),
        }
    })
}

async function loadDashboard() {
    loading.value = true
    try {
        const [scans, gnssCount] = await Promise.all([
            api.listLidarScans({ page: 1, pageSize: 1 }),
            api.getGnssDataCount(),
        ])

        stats.scanTotal = scans.total || 0
        stats.gnssTotal = gnssCount || 0

        const firstScan = scans.items?.[0]
        if (firstScan?.id) {
            const points = await api.listLidarPoints({ scanId: firstScan.id, page: 1, pageSize: 1 })
            stats.recentPoints = points.total || 0
        }

        await Promise.all([
            buildMmwaveTrend(),
            buildGnssTrend(stats.gnssTotal),
        ])
    }
    catch (error: any) {
        ElMessage.error(error?.message || '仪表盘加载失败')
    }
    finally {
        loading.value = false
    }
}

onMounted(() => {
    loadDashboard()
})
</script>

<template>
    <div class="dashboard-wrap">
        <ElRow :gutter="16">
            <ElCol :span="6">
                <ElCard shadow="hover">
                    <ElStatistic title="扫描记录总数" :value="stats.scanTotal" />
                </ElCard>
            </ElCol>
            <ElCol :span="6">
                <ElCard shadow="hover">
                    <ElStatistic title="GNSS 数据量" :value="stats.gnssTotal" />
                </ElCard>
            </ElCol>
            <ElCol :span="6">
                <ElCard shadow="hover">
                    <ElStatistic title="最近点数量" :value="stats.recentPoints" />
                </ElCard>
            </ElCol>
            <ElCol :span="6">
                <ElCard shadow="hover">
                    <ElStatistic title="毫米波目标数" :value="stats.mmwaveObjects" />
                </ElCard>
            </ElCol>
        </ElRow>

        <ElRow :gutter="16" class="mt16">
            <ElCol :span="12">
                <ElCard v-loading="loading" shadow="never">
                    <template #header>
                        <div class="card-title">
                            毫米波目标趋势（随机1000条）
                        </div>
                    </template>
                    <VChart class="chart" :option="mmwaveOption" autoresize />
                </ElCard>
            </ElCol>
            <ElCol :span="12">
                <ElCard v-loading="loading" shadow="never">
                    <template #header>
                        <div class="card-title">
                            GNSS 速度/高度曲线（随机1000条）
                        </div>
                    </template>
                    <VChart class="chart" :option="gnssMotionOption" autoresize />
                </ElCard>
            </ElCol>
        </ElRow>

        <ElRow :gutter="16" class="mt16">
            <ElCol :span="24">
                <ElCard v-loading="loading" shadow="never">
                    <template #header>
                        <div class="card-title">
                            GNSS 卫星数/定位状态曲线（随机1000条）
                        </div>
                    </template>
                    <VChart class="chart" :option="gnssQualityOption" autoresize />
                </ElCard>
            </ElCol>
        </ElRow>
    </div>
</template>

<style scoped>
.dashboard-wrap {
  width: 100%;
}

.card-title {
  font-weight: 700;
}

.mt16 {
  margin-top: 16px;
}

.chart {
  height: 320px;
}
</style>
