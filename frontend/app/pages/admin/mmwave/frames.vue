<script setup lang="ts">
import type { ExportMode, MillimeterWaveLidarFrameResponse } from '~/composables/useICVApi'
import { ElMessage } from 'element-plus'
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useICVApi } from '~/composables/useICVApi'
import { formatDateTime } from '~/utils/datetime'

definePageMeta({
    layout: 'admin',
})

const api = useICVApi()
const route = useRoute()
const router = useRouter()

const loading = ref(false)
const records = ref<MillimeterWaveLidarFrameResponse[]>([])
const total = ref(0)
const exportingMode = ref<ExportMode | null>(null)

const MMWAVE_OBJECT_FIELDS: Record<ExportMode, string[]> = {
    summary: ['id', 'scan_id', 'timestamp', 'meas_counter', 'object_id', 'dist_long', 'dist_lat', 'vrel_long', 'vrel_lat', 'rcs', 'dyn_prop'],
    detail: [
        'id',
        'scan_id',
        'timestamp',
        'meas_counter',
        'nof_objects',
        'interface_version',
        'object_id',
        'dist_long',
        'dist_lat',
        'vrel_long',
        'vrel_lat',
        'rcs',
        'dyn_prop',
        'dist_long_rms',
        'dist_lat_rms',
        'vrel_long_rms',
        'vrel_lat_rms',
        'arel_long_rms',
        'arel_lat_rms',
        'orientation_rms',
        'prob_of_exist',
        'meas_state',
        'arel_long',
        'arel_lat',
        'orientation_angle',
        'object_length',
        'object_width',
        'object_class',
        'collision_warning',
        'created_at',
    ],
}

const query = reactive({
    scanId: route.query.scanId ? Number(route.query.scanId) : undefined as number | undefined,
    measCounterStart: undefined as number | undefined,
    measCounterEnd: undefined as number | undefined,
    page: 1,
    pageSize: 20,
})

watch(() => route.query.scanId, (id) => {
    if (id)
        query.scanId = Number(id)
}, { immediate: true })

async function loadData() {
    if (!query.scanId) {
        ElMessage.warning('请填写 ScanID')
        return
    }

    loading.value = true
    try {
        const data = await api.listMillimeterWaveFrames({
            scanId: query.scanId,
            measCounterStart: query.measCounterStart,
            measCounterEnd: query.measCounterEnd,
            page: query.page,
            pageSize: query.pageSize,
        })
        records.value = data.items || []
        total.value = data.total || 0
    }
    catch (error: any) {
        ElMessage.error(error?.message || '毫米波目标对象加载失败')
    }
    finally {
        loading.value = false
    }
}

async function onSearch() {
    query.page = 1
    await loadData()
}

async function resetFilters() {
    query.measCounterStart = undefined
    query.measCounterEnd = undefined
    query.page = 1
    await loadData()
}

async function waitForTaskCompletion(taskId: number) {
    for (let attempt = 0; attempt < 90; attempt++) {
        const current = await api.getExportTask(taskId)
        if (current.status === 'COMPLETED') {
            return current
        }
        if (current.status === 'FAILED') {
            throw new Error(current.errorMessage || '导出任务失败')
        }
        await new Promise(resolve => setTimeout(resolve, 2000))
    }
    throw new Error('导出任务超时，请稍后重试')
}

async function triggerDownload(taskId: number, fallbackName: string) {
    const blob = await api.downloadExportTask(taskId)
    const objectUrl = URL.createObjectURL(blob)
    const anchor = document.createElement('a')
    anchor.href = objectUrl
    anchor.download = fallbackName
    document.body.appendChild(anchor)
    anchor.click()
    document.body.removeChild(anchor)
    URL.revokeObjectURL(objectUrl)
}

async function exportByMode(mode: ExportMode) {
    if (!query.scanId) {
        ElMessage.warning('请先填写 ScanID')
        return
    }

    exportingMode.value = mode
    try {
        const created = await api.createExportTask({
            taskName: `mmwave-object-${mode}-${new Date().toISOString()}`,
            dataType: 'mmwave',
            dataset: 'mmwave.object',
            mode,
            fields: MMWAVE_OBJECT_FIELDS[mode],
            filters: {
                scanId: query.scanId,
                measCounterStart: query.measCounterStart,
                measCounterEnd: query.measCounterEnd,
            },
        })

        ElMessage.success(`导出任务已创建（#${created.id}），正在后台处理...`)
        const completed = await waitForTaskCompletion(created.id)
        await triggerDownload(completed.id, completed.fileName || `mmwave-object-${mode}.csv`)
        ElMessage.success('导出完成，已开始下载')
    }
    catch (error: any) {
        ElMessage.error(error?.message || '导出失败')
    }
    finally {
        exportingMode.value = null
    }
}

onMounted(() => {
    if (query.scanId) {
        loadData()
    }
})
</script>

<template>
    <ElCard shadow="never">
        <template #header>
            <div class="card-header">
                <div class="card-title">
                    毫米波目标对象列表
                </div>
                <ElButton @click="router.push('/admin/mmwave/list')">
                    返回扫描列表
                </ElButton>
            </div>
        </template>

        <ElForm inline class="filter-form">
            <ElFormItem label="ScanID">
                <ElInputNumber v-model="query.scanId" :min="1" :controls="false" />
            </ElFormItem>
            <ElFormItem label="起始计数">
                <ElInputNumber v-model="query.measCounterStart" :min="0" :controls="false" />
            </ElFormItem>
            <ElFormItem label="结束计数">
                <ElInputNumber v-model="query.measCounterEnd" :min="0" :controls="false" />
            </ElFormItem>
            <ElFormItem>
                <ElSpace>
                    <ElButton type="primary" @click="onSearch">
                        查询
                    </ElButton>
                    <ElButton @click="resetFilters">
                        重置
                    </ElButton>
                    <ElButton :loading="exportingMode === 'summary'" @click="exportByMode('summary')">
                        导出数据
                    </ElButton>
                    <ElButton type="success" plain :loading="exportingMode === 'detail'" @click="exportByMode('detail')">
                        导出整表
                    </ElButton>
                </ElSpace>
            </ElFormItem>
        </ElForm>

        <ElTable v-loading="loading" :data="records" border stripe style="width: 100%">
            <ElTableColumn prop="scanId" label="ScanID" width="100" />
            <ElTableColumn prop="objectId" label="目标ID" width="90" />
            <ElTableColumn prop="id" label="ID" width="90" />
            <ElTableColumn label="时间" min-width="220">
                <template #default="{ row }">
                    {{ formatDateTime(row.timestamp, { withMilliseconds: true }) }}
                </template>
            </ElTableColumn>
            <ElTableColumn prop="distLong" label="纵向距离(m)" width="120">
                <template #default="{ row }">
                    {{ row.distLong.toFixed(2) }}
                </template>
            </ElTableColumn>
            <ElTableColumn prop="distLat" label="横向距离(m)" width="120">
                <template #default="{ row }">
                    {{ row.distLat.toFixed(2) }}
                </template>
            </ElTableColumn>
            <ElTableColumn prop="vrelLong" label="纵向速度(m/s)" width="130" />
            <ElTableColumn prop="vrelLat" label="横向速度(m/s)" width="130" />
            <ElTableColumn prop="rcs" label="RCS" width="90" />
            <ElTableColumn prop="dynProp" label="动态属性" width="90" />
            <ElTableColumn prop="distLongRms" label="纵向距离RMS" width="120" />
            <ElTableColumn prop="distLatRms" label="横向距离RMS" width="120" />
            <ElTableColumn prop="vrelLongRms" label="纵向速度RMS" width="120" />
            <ElTableColumn prop="vrelLatRms" label="横向速度RMS" width="120" />
            <ElTableColumn prop="arelLongRms" label="纵向加速度RMS" width="130" />
            <ElTableColumn prop="arelLatRms" label="横向加速度RMS" width="130" />
            <ElTableColumn prop="orientationRms" label="朝向RMS" width="100" />
            <ElTableColumn prop="probOfExist" label="存在概率" width="100" />
            <ElTableColumn prop="measState" label="测量状态" width="100" />
        </ElTable>

        <div class="pagination-wrap">
            <ElPagination
                v-model:current-page="query.page"
                v-model:page-size="query.pageSize"
                :total="total"
                :page-sizes="[20, 50, 100]"
                layout="total, sizes, prev, pager, next"
                @change="loadData"
            />
        </div>
    </ElCard>
</template>

<style scoped>
.card-title {
  font-weight: 700;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.filter-form {
  margin-bottom: 8px;
}

.pagination-wrap {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
