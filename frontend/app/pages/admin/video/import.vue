<template>
  <ElCard shadow="never" class="mb16">
    <template #header>
      <div class="card-header">
        <div class="card-title">视频处理任务</div>
        <ElButton text @click="refreshList">刷新列表</ElButton>
      </div>
    </template>

    <ElForm label-width="180px" class="import-form">
      <ElFormItem label="视频文件（支持批量）">
        <ElUpload ref="uploadRef" drag :auto-upload="false" multiple accept="video/*,.mp4,.mov,.avi,.mkv"
          :on-change="handleFileChange" :on-remove="handleFileRemove">
          <ElIcon class="el-icon--upload">
            <UploadFilled />
          </ElIcon>
          <div class="el-upload__text">拖拽视频到此处，或<em>点击上传</em>（支持多选）</div>
        </ElUpload>
        <div v-if="selectedFiles.length > 0" class="field-tip">
          已选择 {{ selectedFiles.length }} 个文件
        </div>
      </ElFormItem>

      <ElFormItem label="JPEG 压缩质量">
        <ElInputNumber v-model="form.quality" :min="1" :max="100" :step="1" />
      </ElFormItem>

      <ElFormItem label="抽帧间隔">
        <ElInputNumber v-model="form.frameInterval" :min="1" :step="1" />
      </ElFormItem>

      <ElFormItem>
        <ElSpace>
          <ElButton type="primary" :loading="submitting" @click="submit">开始处理</ElButton>
          <ElButton @click="resetForm">重置</ElButton>
        </ElSpace>
      </ElFormItem>
    </ElForm>
  </ElCard>

  <ElCard shadow="never" class="mb16">
    <template #header>
      <div class="card-header">
        <div class="card-title">任务列表</div>
        <ElSelect v-model="statusFilter" placeholder="状态筛选" clearable style="width: 180px" @change="refreshList">
          <ElOption label="PENDING" value="PENDING" />
          <ElOption label="RUNNING" value="RUNNING" />
          <ElOption label="COMPLETED" value="COMPLETED" />
          <ElOption label="FAILED" value="FAILED" />
          <ElOption label="CANCELED" value="CANCELED" />
        </ElSelect>
      </div>
    </template>

    <ElTable :data="processes" border stripe height="560" v-loading="listLoading">
      <ElTableColumn prop="id" label="任务ID" width="90" />
      <ElTableColumn prop="original_name" label="文件名" min-width="180" show-overflow-tooltip />
      <ElTableColumn label="状态" width="110">
        <template #default="{ row }">
          <ElTag :type="statusTagType(row.status)">{{ row.status }}</ElTag>
        </template>
      </ElTableColumn>
      <ElTableColumn prop="extracted_count" label="提取帧" width="90" />
      <ElTableColumn prop="created_at" label="创建时间" min-width="160" />
    </ElTable>
  </ElCard>
</template>

<script setup lang="ts">
import { UploadFilled } from '@element-plus/icons-vue'
import { ElMessage, type UploadInstance, type UploadProps } from 'element-plus'
import { onMounted, onUnmounted, reactive, ref } from 'vue'
import { useICVApi, type VideoProcessPublic } from '~/composables/useICVApi'

definePageMeta({
  layout: 'admin'
})

const api = useICVApi()
const uploadRef = ref<UploadInstance>()

const submitting = ref(false)
const listLoading = ref(false)

const selectedFiles = ref<File[]>([])
const processes = ref<VideoProcessPublic[]>([])
const statusFilter = ref<string>('')
const pollingIds = ref<Set<number>>(new Set())
const pollingTimer = ref<ReturnType<typeof setInterval> | null>(null)

const form = reactive({
  quality: 70,
  frameInterval: 1,
})

const handleFileChange: UploadProps['onChange'] = (uploadFile) => {
  if (uploadFile.raw) {
    selectedFiles.value.push(uploadFile.raw)
  }
}

const handleFileRemove: UploadProps['onRemove'] = (uploadFile) => {
  const raw = uploadFile.raw
  if (raw) {
    selectedFiles.value = selectedFiles.value.filter(f => f !== raw)
  }
}

const isTerminalStatus = (status?: string) => {
  return status === 'COMPLETED' || status === 'FAILED' || status === 'CANCELED'
}

const statusTagType = (status?: string) => {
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

const refreshList = async () => {
  listLoading.value = true
  try {
    processes.value = (await api.listVideoProcesses({
      status: statusFilter.value || undefined,
    })) || []
  }
  catch (error: any) {
    ElMessage.error(error?.message || '获取任务列表失败')
  }
  finally {
    listLoading.value = false
  }
}

const stopPolling = () => {
  if (pollingTimer.value) {
    clearInterval(pollingTimer.value)
    pollingTimer.value = null
  }
  pollingIds.value.clear()
}

const startPolling = (processIds: number[]) => {
  for (const id of processIds) {
    pollingIds.value.add(id)
  }
  if (pollingTimer.value) return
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

const submit = async () => {
  if (selectedFiles.value.length === 0) {
    ElMessage.warning('请先选择视频文件')
    return
  }

  submitting.value = true
  try {
    const records = await api.batchCreateVideoProcess(selectedFiles.value, {
      quality: form.quality,
      frameInterval: form.frameInterval,
    })
    ElMessage.success(`已创建 ${records.length} 个视频处理任务`)
    await refreshList()
    const activeIds = records.filter(r => !isTerminalStatus(r.status)).map(r => r.id)
    if (activeIds.length > 0) {
      startPolling(activeIds)
    }
  }
  catch (error: any) {
    ElMessage.error(error?.message || '创建视频处理任务失败')
  }
  finally {
    submitting.value = false
  }
}

const resetForm = () => {
  selectedFiles.value = []
  form.quality = 70
  form.frameInterval = 1
  stopPolling()
  uploadRef.value?.clearFiles()
}

onMounted(async () => {
  await refreshList()
})

onUnmounted(() => {
  stopPolling()
})
</script>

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

.import-form {
  max-width: 720px;
}

.field-tip {
  margin-left: 10px;
  color: #909399;
  font-size: 12px;
}

.w-full {
  width: 100%;
}

.mb16 {
  margin-bottom: 16px;
}
</style>
