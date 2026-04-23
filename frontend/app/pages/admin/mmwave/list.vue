<script setup lang="ts">
import type { ExportMode, MillimeterWaveLidarScanResponse } from '~/composables/useICVApi'
import { ElMessage } from 'element-plus'
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useICVApi } from '~/composables/useICVApi'
import { formatDateTime } from '~/utils/datetime'

definePageMeta({
    layout: 'admin',
})

const api = useICVApi()
const router = useRouter()
const auth = useAuth()

const canImport = computed(() => {
    if (!auth.access.value)
        return true
    return auth.hasPermission('mmwave:import')
})

const loading = ref(false)
const records = ref<MillimeterWaveLidarScanResponse[]>([])
const exportingMode = ref<ExportMode | null>(null)
const query = reactive({
    fileName: '',
    startTime: '',
    endTime: '',
})
const pager = reactive({
    page: 1,
    pageSize: 20,
    total: 0,
})

const MMWAVE_SCAN_FIELDS: Record<ExportMode, string[]> = {
    summary: ['id', 'file_name', 'sensor_id', 'total_frames', 'objects_stored', 'status', 'created_at'],
    detail: ['id', 'file_name', 'sensor_id', 'total_frames', 'objects_stored', 'status', 'created_at'],
}

async function loadData() {
    if ((query.startTime && !query.endTime) || (!query.startTime && query.endTime)) {
        ElMessage.warning('请同时填写开始和结束时间')
        return
    }

    loading.value = true
    try {
        const data = await api.listMillimeterWaveScans({
            fileName: query.fileName || undefined,
            startTime: query.startTime || undefined,
            endTime: query.endTime || undefined,
            page: pager.page,
            pageSize: pager.pageSize,
        })
        records.value = data.items || []
        pager.total = data.total || 0
    }
    catch (error: any) {
        ElMessage.error(error?.message || '毫米波扫描记录加载失败')
    }
    finally {
        loading.value = false
    }
}

async function onSearch() {
    pager.page = 1
    await loadData()
}

async function resetFilters() {
    query.fileName = ''
    query.startTime = ''
    query.endTime = ''
    pager.page = 1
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
    if ((query.startTime && !query.endTime) || (!query.startTime && query.endTime)) {
        ElMessage.warning('导出前请同时填写开始和结束时间')
        return
    }

    exportingMode.value = mode
    try {
        const created = await api.createExportTask({
            taskName: `mmwave-scan-${mode}-${new Date().toISOString()}`,
            dataType: 'mmwave',
            dataset: 'mmwave.scan',
            mode,
            fields: MMWAVE_SCAN_FIELDS[mode],
            startTime: query.startTime || undefined,
            endTime: query.endTime || undefined,
            filters: {
                fileName: query.fileName || undefined,
                startTime: query.startTime || undefined,
                endTime: query.endTime || undefined,
            },
        })

        ElMessage.success(`导出任务已创建（#${created.id}），正在后台处理...`)
        const completed = await waitForTaskCompletion(created.id)
        await triggerDownload(completed.id, completed.fileName || `mmwave-scan-${mode}.csv`)
        ElMessage.success('导出完成，已开始下载')
    }
    catch (error: any) {
        ElMessage.error(error?.message || '导出失败')
    }
    finally {
        exportingMode.value = null
    }
}

onMounted(loadData)
</script>

<template>
    <ElCard shadow="never">
        <template #header>
            <div class="card-header">
                <div class="card-title">
                    毫米波扫描记录
                </div>
                <ElButton v-if="canImport" @click="router.push('/admin/mmwave/import')">
                    前往数据导入
                </ElButton>
            </div>
        </template>

        <ElForm inline class="filter-form">
            <ElFormItem label="文件名">
                <ElInput v-model="query.fileName" placeholder="导入文件名" clearable />
            </ElFormItem>
            <ElFormItem label="开始时间">
                <ElDatePicker v-model="query.startTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="开始时间" clearable />
            </ElFormItem>
            <ElFormItem label="结束时间">
                <ElDatePicker v-model="query.endTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="结束时间" clearable />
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
            <ElTableColumn prop="id" label="ScanID" width="100" />
            <ElTableColumn prop="fileName" label="文件名" min-width="220" show-overflow-tooltip />
            <ElTableColumn prop="sensorId" label="SensorID" width="110" />
            <ElTableColumn prop="totalFrames" label="总帧数" width="120" />
            <ElTableColumn prop="objectsStored" label="入库目标数" width="130" />
            <ElTableColumn prop="status" label="状态" width="120" />
            <ElTableColumn label="导入时间" min-width="180">
                <template #default="{ row }">
                    {{ formatDateTime(row.createdAt) }}
                </template>
            </ElTableColumn>
            <ElTableColumn label="功能菜单" width="120" fixed="right">
                <template #default="scope">
                    <ElButton link type="primary" @click="router.push(`/admin/mmwave/frames?scanId=${scope.row.id}`)">
                        查看目标
                    </ElButton>
                </template>
            </ElTableColumn>
        </ElTable>

        <div class="pagination-wrap">
            <ElPagination
                v-model:current-page="pager.page"
                v-model:page-size="pager.pageSize"
                :total="pager.total"
                :page-sizes="[10, 20, 50, 100]"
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
