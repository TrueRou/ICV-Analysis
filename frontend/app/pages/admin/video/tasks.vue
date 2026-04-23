<script setup lang="ts">
import type { VideoProcessPublic } from '~/composables/useICVApi'
import { ElMessage } from 'element-plus'
import { onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useICVApi } from '~/composables/useICVApi'
import { formatDateTime } from '~/utils/datetime'

definePageMeta({
    layout: 'admin',
})

const api = useICVApi()
const router = useRouter()

const listLoading = ref(false)
const processes = ref<VideoProcessPublic[]>([])
const statusFilter = ref<string>('')
const pollingIds = ref<Set<number>>(new Set())
const pollingTimer = ref<ReturnType<typeof setInterval> | null>(null)

function isTerminalStatus(status?: string) {
    return status === 'COMPLETED' || status === 'FAILED' || status === 'CANCELED'
}

function statusTagType(status?: string) {
    if (status === 'COMPLETED')
        return 'success'
    if (status === 'FAILED')
        return 'danger'
    if (status === 'RUNNING')
        return 'warning'
    if (status === 'CANCELED')
        return 'info'
    return undefined
}

function stopPolling() {
    if (pollingTimer.value) {
        clearInterval(pollingTimer.value)
        pollingTimer.value = null
    }
    pollingIds.value.clear()
}

async function refreshList() {
    listLoading.value = true
    try {
        processes.value = (await api.listVideoProcesses({
            status: statusFilter.value || undefined,
        })) || []

        const activeIds = processes.value
            .filter(item => !isTerminalStatus(item.status))
            .map(item => item.id)

        if (activeIds.length > 0) {
            activeIds.forEach(id => pollingIds.value.add(id))
            startPolling()
        }
        else {
            stopPolling()
        }
    }
    catch (error: any) {
        ElMessage.error(error?.message || '获取任务列表失败')
    }
    finally {
        listLoading.value = false
    }
}

function startPolling() {
    if (pollingTimer.value)
        return
    pollingTimer.value = setInterval(async () => {
        if (pollingIds.value.size === 0) {
            stopPolling()
            return
        }

        await refreshList()
        for (const id of [...pollingIds.value]) {
            try {
                const detail = await api.getVideoProcess(id)
                if (isTerminalStatus(detail.status)) {
                    pollingIds.value.delete(id)
                }
            }
            catch {
                pollingIds.value.delete(id)
            }
        }

        if (pollingIds.value.size === 0) {
            stopPolling()
        }
    }, 2000)
}

onMounted(async () => {
    await refreshList()
})

onUnmounted(() => {
    stopPolling()
})
</script>

<template>
    <ElCard shadow="never" class="mb16">
        <template #header>
            <div class="card-header">
                <div class="card-title">
                    视频处理任务列表
                </div>
                <ElSpace>
                    <ElSelect v-model="statusFilter" placeholder="状态筛选" clearable style="width: 180px" @change="refreshList">
                        <ElOption label="PENDING" value="PENDING" />
                        <ElOption label="RUNNING" value="RUNNING" />
                        <ElOption label="COMPLETED" value="COMPLETED" />
                        <ElOption label="FAILED" value="FAILED" />
                        <ElOption label="CANCELED" value="CANCELED" />
                    </ElSelect>
                    <ElButton @click="router.push('/admin/video/import')">
                        前往视频上传
                    </ElButton>
                    <ElButton text @click="refreshList">
                        刷新列表
                    </ElButton>
                </ElSpace>
            </div>
        </template>

        <ElTable v-loading="listLoading" :data="processes" border stripe height="560">
            <ElTableColumn prop="id" label="任务ID" width="90" />
            <ElTableColumn prop="original_name" label="文件名" min-width="180" show-overflow-tooltip />
            <ElTableColumn label="状态" width="110">
                <template #default="{ row }">
                    <ElTag :type="statusTagType(row.status)">
                        {{ row.status }}
                    </ElTag>
                </template>
            </ElTableColumn>
            <ElTableColumn prop="frame_count" label="总帧数" width="90" />
            <ElTableColumn prop="extracted_count" label="提取帧" width="90" />
            <ElTableColumn prop="duration_seconds" label="时长(秒)" width="100">
                <template #default="{ row }">
                    {{ Number(row.duration_seconds).toFixed(2) }}
                </template>
            </ElTableColumn>
            <ElTableColumn label="创建时间" min-width="170">
                <template #default="{ row }">
                    {{ formatDateTime(row.created_at) }}
                </template>
            </ElTableColumn>
            <ElTableColumn label="更新时间" min-width="170">
                <template #default="{ row }">
                    {{ formatDateTime(row.updated_at) }}
                </template>
            </ElTableColumn>
            <ElTableColumn label="完成时间" min-width="170">
                <template #default="{ row }">
                    {{ formatDateTime(row.completed_at) }}
                </template>
            </ElTableColumn>
        </ElTable>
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

.mb16 {
  margin-bottom: 16px;
}
</style>
