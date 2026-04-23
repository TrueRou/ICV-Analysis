<script setup lang="ts">
import type { ExportTaskResponse } from '~/composables/useICVApi'
import { ElMessage } from 'element-plus'
import { onMounted, reactive, ref } from 'vue'
import { useICVApi } from '~/composables/useICVApi'
import { formatDateTime } from '~/utils/datetime'

definePageMeta({
    layout: 'admin',
})

const api = useICVApi()

const loading = ref(false)
const downloadingTaskId = ref<number | null>(null)
const records = ref<ExportTaskResponse[]>([])

const query = reactive({
    taskName: '',
    status: '' as '' | 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED',
})

const pager = reactive({
    page: 1,
    pageSize: 20,
    total: 0,
})

async function loadTasks() {
    loading.value = true
    try {
        const data = await api.listExportTasks({
            page: pager.page,
            pageSize: pager.pageSize,
            status: query.status,
            taskName: query.taskName || undefined,
        })
        records.value = data.items || []
        pager.total = data.total || 0
    }
    catch (error: any) {
        ElMessage.error(error?.message || '导出任务加载失败')
    }
    finally {
        loading.value = false
    }
}

async function onSearch() {
    pager.page = 1
    await loadTasks()
}

async function resetFilters() {
    query.taskName = ''
    query.status = ''
    pager.page = 1
    await loadTasks()
}

async function downloadTaskFile(taskId: number, fileName?: string) {
    downloadingTaskId.value = taskId
    try {
        const blob = await api.downloadExportTask(taskId)
        const objectUrl = URL.createObjectURL(blob)
        const anchor = document.createElement('a')
        anchor.href = objectUrl
        anchor.download = fileName || `export-${taskId}.csv`
        document.body.appendChild(anchor)
        anchor.click()
        document.body.removeChild(anchor)
        URL.revokeObjectURL(objectUrl)
        ElMessage.success('下载已开始')
    }
    catch (error: any) {
        ElMessage.error(error?.message || '下载失败')
    }
    finally {
        downloadingTaskId.value = null
    }
}

onMounted(loadTasks)
</script>

<template>
    <ElCard shadow="never">
        <template #header>
            <div class="card-header">
                <div class="card-title">
                    导出任务查询
                </div>
                <ElButton :loading="loading" @click="loadTasks">
                    刷新
                </ElButton>
            </div>
        </template>

        <ElForm inline class="filter-form">
            <ElFormItem label="任务名称">
                <ElInput v-model="query.taskName" placeholder="按任务名称搜索" clearable />
            </ElFormItem>
            <ElFormItem label="任务状态">
                <ElSelect v-model="query.status" clearable placeholder="全部状态" style="width: 160px;">
                    <ElOption label="排队中" value="PENDING" />
                    <ElOption label="执行中" value="RUNNING" />
                    <ElOption label="已完成" value="COMPLETED" />
                    <ElOption label="失败" value="FAILED" />
                </ElSelect>
            </ElFormItem>
            <ElFormItem>
                <ElSpace>
                    <ElButton type="primary" :loading="loading" @click="onSearch">
                        查询
                    </ElButton>
                    <ElButton @click="resetFilters">
                        重置
                    </ElButton>
                </ElSpace>
            </ElFormItem>
        </ElForm>

        <ElTable v-loading="loading" :data="records" border stripe style="width: 100%">
            <ElTableColumn prop="id" label="任务ID" width="90" />
            <ElTableColumn prop="taskName" label="任务名称" min-width="220" show-overflow-tooltip />
            <ElTableColumn prop="dataset" label="数据集" min-width="140" />
            <ElTableColumn prop="mode" label="模式" width="100" />
            <ElTableColumn prop="status" label="状态" width="120" />
            <ElTableColumn label="创建时间" min-width="180">
                <template #default="{ row }">
                    {{ formatDateTime(row.createdAt) }}
                </template>
            </ElTableColumn>
            <ElTableColumn label="完成时间" min-width="180">
                <template #default="{ row }">
                    {{ formatDateTime(row.finishedAt) }}
                </template>
            </ElTableColumn>
            <ElTableColumn prop="fileName" label="文件名" min-width="220" show-overflow-tooltip />
            <ElTableColumn label="操作" width="150" fixed="right">
                <template #default="scope">
                    <ElButton
                        link
                        type="primary"
                        :disabled="scope.row.status !== 'COMPLETED'"
                        :loading="downloadingTaskId === scope.row.id"
                        @click="downloadTaskFile(scope.row.id, scope.row.fileName)"
                    >
                        重新下载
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
                @change="loadTasks"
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
