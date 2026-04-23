<script setup lang="ts">
import type { ExportMode } from '~/composables/useICVApi'
import { ElMessage } from 'element-plus'
import { reactive, ref, watch } from 'vue'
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
const records = ref<any[]>([])
const total = ref(0)
const exportingMode = ref<ExportMode | null>(null)

const LIDAR_POINT_FIELDS: Record<ExportMode, string[]> = {
    summary: ['id', 'scan_id', 'frame_id', 'timestamp', 'x', 'y', 'z', 'intensity'],
    detail: ['id', 'scan_id', 'frame_id', 'timestamp', 'x', 'y', 'z', 'intensity'],
}

const query = reactive<any>({
    scanId: route.query.scanId ? Number(route.query.scanId) : undefined,
    frameId: undefined,
    startTime: undefined as number | undefined,
    endTime: undefined as number | undefined,
    page: 1,
    pageSize: 20,
})

watch(() => route.query.scanId, (id) => {
    if (id)
        query.scanId = Number(id)
}, { immediate: true })

watch(() => route.query.frameId, (id) => {
    if (id)
        query.frameId = Number(id)
}, { immediate: true })

function formatDecimal(row: any, column: any, value: any) {
    return Number(value).toFixed(3)
}

async function loadData() {
    if (!query.scanId) {
        ElMessage.warning('请填写 ScanID')
        return
    }

    loading.value = true
    try {
        const data = await api.listLidarPoints({
            scanId: query.scanId ? Number(query.scanId) : undefined,
            frameId: query.frameId ? Number(query.frameId) : undefined,
            startTime: query.startTime ?? undefined,
            endTime: query.endTime ?? undefined,
            page: query.page,
            pageSize: query.pageSize,
        })
        records.value = data.items || []
        total.value = data.total || 0
    }
    catch (error: any) {
        ElMessage.error(error?.message || '点数据加载失败')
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
    query.frameId = undefined
    query.startTime = undefined
    query.endTime = undefined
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

    if ((query.startTime && !query.endTime) || (!query.startTime && query.endTime)) {
        ElMessage.warning('导出前请同时填写开始和结束时间')
        return
    }

    exportingMode.value = mode
    try {
        const created = await api.createExportTask({
            taskName: `lidar-point-${mode}-${new Date().toISOString()}`,
            dataType: 'lidar',
            dataset: 'lidar.point',
            mode,
            fields: LIDAR_POINT_FIELDS[mode],
            startTime: query.startTime ?? undefined,
            endTime: query.endTime ?? undefined,
            filters: {
                scanId: Number(query.scanId),
                frameId: query.frameId ? Number(query.frameId) : undefined,
                startTime: query.startTime ?? undefined,
                endTime: query.endTime ?? undefined,
            },
        })

        ElMessage.success(`导出任务已创建（#${created.id}），正在后台处理...`)
        const completed = await waitForTaskCompletion(created.id)
        await triggerDownload(completed.id, completed.fileName || `lidar-point-${mode}.csv`)
        ElMessage.success('导出完成，已开始下载')
    }
    catch (error: any) {
        ElMessage.error(error?.message || '导出失败')
    }
    finally {
        exportingMode.value = null
    }
}
</script>

<template>
    <ElCard shadow="never">
        <template #header>
            <div class="card-header">
                <div class="card-title">
                    激光雷达点数据
                </div>
                <ElButton @click="router.push('/admin/lidar/list')">
                    返回数据列表
                </ElButton>
            </div>
        </template>

        <ElForm inline class="filter-form">
            <ElFormItem label="ScanID">
                <ElInputNumber v-model="query.scanId" :min="1" :controls="false" />
            </ElFormItem>
            <ElFormItem label="FrameID">
                <ElInputNumber v-model="query.frameId" :min="1" :controls="false" />
            </ElFormItem>
            <ElFormItem label="开始时间(Unix秒)">
                <ElInputNumber v-model="query.startTime" :min="0" :controls="false" placeholder="开始时间" />
            </ElFormItem>
            <ElFormItem label="结束时间(Unix秒)">
                <ElInputNumber v-model="query.endTime" :min="0" :controls="false" placeholder="结束时间" />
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
            <ElTableColumn prop="id" label="PointID" width="110" />
            <ElTableColumn prop="scanId" label="ScanID" width="110" />
            <ElTableColumn prop="frameId" label="FrameID" width="110" />
            <ElTableColumn label="时间戳" min-width="180">
                <template #default="{ row }">
                    {{ formatDateTime(row.timestamp) }}
                </template>
            </ElTableColumn>
            <ElTableColumn prop="x" :formatter="formatDecimal" label="X" width="120" />
            <ElTableColumn prop="y" :formatter="formatDecimal" label="Y" width="120" />
            <ElTableColumn prop="z" :formatter="formatDecimal" label="Z" width="120" />
            <ElTableColumn prop="intensity" label="反射率" width="110" />
            <ElTableColumn label="功能菜单" width="120" fixed="right">
                <template #default="scope">
                    <ElButton link type="primary" @click="router.push(`/admin/lidar/frames?scanId=${scope.row.scanId}`)">
                        查看帧数据
                    </ElButton>
                </template>
            </ElTableColumn>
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
