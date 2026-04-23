<script setup lang="ts">
import type { ExportMode, GnssData } from '~/composables/useICVApi'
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
const loading = ref(false)
const clearing = ref(false)
const records = ref<GnssData[]>([])
const query = reactive({
    startTime: '',
    endTime: '',
    page: 1,
    pageSize: 20,
    total: 0,
})

const detailVisible = ref(false)
const detail = ref<GnssData | null>(null)
const exportingMode = ref<ExportMode | null>(null)

const GNSS_FIELDS: Record<ExportMode, string[]> = {
    summary: ['id', 'timestamp', 'latitude', 'longitude', 'altitude', 'heading', 'pitch', 'roll', 'created_at'],
    detail: ['id', 'timestamp', 'header', 'gps_week', 'gps_time', 'heading', 'pitch', 'roll', 'gyro_x', 'gyro_y', 'gyro_z', 'acc_x', 'acc_y', 'acc_z', 'latitude', 'longitude', 'altitude', 've', 'vn', 'vu', 'v', 'nsv1', 'nsv2', 'status', 'age', 'warning', 'cs', 'raw_data', 'created_at'],
}

const canImport = computed(() => {
    if (!auth.access.value)
        return true
    return auth.hasPermission('gnss:import')
})

const canDelete = computed(() => {
    if (!auth.access.value)
        return true
    return auth.hasPermission('gnss:delete')
})

function formatSpeedKmh(speedMs?: number | null) {
    if (speedMs === null || speedMs === undefined || Number.isNaN(Number(speedMs))) {
        return '-'
    }
    return (Number(speedMs) * 3.6).toFixed(2)
}

function refreshPage() {
    loadData()
}

async function loadData() {
    if ((query.startTime && !query.endTime) || (!query.startTime && query.endTime)) {
        ElMessage.warning('请同时填写开始和结束时间')
        return
    }

    loading.value = true
    try {
        const result = await api.listGnssDataPaged({
            startTime: query.startTime || undefined,
            endTime: query.endTime || undefined,
            page: query.page,
            pageSize: query.pageSize,
        })
        records.value = result.items
        query.total = result.total
    }
    catch (error: any) {
        records.value = []
        query.total = 0
        ElMessage.error(error?.message || 'GNSS 数据加载失败')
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
    query.startTime = ''
    query.endTime = ''
    query.page = 1
    await loadData()
}

async function showDetail(id: number) {
    try {
        detail.value = await api.getGnssDataById(id)
        detailVisible.value = true
    }
    catch (error: any) {
        ElMessage.error(error?.message || 'GNSS 详情加载失败')
    }
}

async function clearAll() {
    if (!canDelete.value) {
        ElMessage.warning('当前账号没有清空 GNSS 数据权限')
        return
    }

    clearing.value = true
    try {
        const result = await api.deleteAllGnssData()
        ElMessage.success(`已清空 ${result.deletedCount || 0} 条 GNSS 数据`)
        query.page = 1
        await loadData()
    }
    catch (error: any) {
        ElMessage.error(error?.message || '清空 GNSS 数据失败')
    }
    finally {
        clearing.value = false
    }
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
    throw new Error('导出任务超时，请稍后在导出页查看状态')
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
            taskName: `gnss-${mode}-${new Date().toISOString()}`,
            dataType: 'gnss',
            dataset: 'gnss.data',
            mode,
            fields: GNSS_FIELDS[mode],
            startTime: query.startTime || undefined,
            endTime: query.endTime || undefined,
            filters: {
                startTime: query.startTime || undefined,
                endTime: query.endTime || undefined,
            },
        })

        ElMessage.success(`导出任务已创建（#${created.id}），正在后台处理...`)
        const completed = await waitForTaskCompletion(created.id)
        await triggerDownload(completed.id, completed.fileName || `gnss-${mode}.csv`)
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
                    GNSS 数据列表
                </div>
                <ElSpace>
                    <ElButton v-if="canImport" @click="router.push('/admin/gnss/import')">
                        前往数据导入
                    </ElButton>
                    <ElPopconfirm v-if="canDelete" title="确认清空全部 GNSS 数据？" @confirm="clearAll">
                        <template #reference>
                            <ElButton type="danger" plain :loading="clearing">
                                清空全部
                            </ElButton>
                        </template>
                    </ElPopconfirm>
                </ElSpace>
            </div>
        </template>

        <ElForm inline class="filter-form">
            <ElFormItem label="开始时间">
                <ElDatePicker
                    v-model="query.startTime"
                    type="datetime"
                    value-format="YYYY-MM-DDTHH:mm:ss"
                    placeholder="开始时间"
                    clearable
                />
            </ElFormItem>
            <ElFormItem label="结束时间">
                <ElDatePicker
                    v-model="query.endTime"
                    type="datetime"
                    value-format="YYYY-MM-DDTHH:mm:ss"
                    placeholder="结束时间"
                    clearable
                />
            </ElFormItem>
            <ElFormItem>
                <ElSpace>
                    <ElButton type="primary" :loading="loading" @click="onSearch">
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
            <ElTableColumn prop="id" label="ID" min-width="100" />
            <ElTableColumn label="时间" min-width="180">
                <template #default="{ row }">
                    {{ formatDateTime(row.createdAt, { withMilliseconds: true }) }}
                </template>
            </ElTableColumn>
            <ElTableColumn prop="latitude" label="纬度" min-width="140" />
            <ElTableColumn prop="longitude" label="经度" min-width="140" />
            <ElTableColumn prop="altitude" label="高度" min-width="120" />
            <ElTableColumn label="功能菜单" width="120" fixed="right">
                <template #default="scope">
                    <ElButton link type="primary" @click="showDetail(scope.row.id)">
                        查看
                    </ElButton>
                </template>
            </ElTableColumn>
        </ElTable>

        <div class="pagination-wrap">
            <ElPagination
                v-model:current-page="query.page"
                v-model:page-size="query.pageSize"
                :total="query.total"
                :page-sizes="[10, 20, 50, 100]"
                layout="total, sizes, prev, pager, next"
                @change="refreshPage"
            />
        </div>

        <ElDialog v-model="detailVisible" title="GNSS 详情" width="760px">
            <ElDescriptions :column="2" border>
                <ElDescriptionsItem label="ID">
                    {{ detail?.id || '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="创建时间">
                    {{ formatDateTime(detail?.createdAt) }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="时间戳">
                    {{ formatDateTime(detail?.timestamp, { withMilliseconds: true }) }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="GPS Week">
                    {{ detail?.gpsWeek ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="GPS Time">
                    {{ detail?.gpsTime ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="纬度">
                    {{ detail?.latitude ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="经度">
                    {{ detail?.longitude ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="高度">
                    {{ detail?.altitude ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="状态">
                    {{ detail?.status || '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="航向角">
                    {{ detail?.heading ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="俯仰角">
                    {{ detail?.pitch ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="横滚角">
                    {{ detail?.roll ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="东向速度">
                    {{ detail?.ve ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="北向速度">
                    {{ detail?.vn ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="天向速度">
                    {{ detail?.vu ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="车辆速度(km/h)">
                    {{ formatSpeedKmh(detail?.v) }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="车辆速度原始值(m/s)">
                    {{ detail?.v ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="主天线卫星数">
                    {{ detail?.nsv1 ?? '-' }}
                </ElDescriptionsItem>
                <ElDescriptionsItem label="副天线卫星数">
                    {{ detail?.nsv2 ?? '-' }}
                </ElDescriptionsItem>
            </ElDescriptions>
        </ElDialog>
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
