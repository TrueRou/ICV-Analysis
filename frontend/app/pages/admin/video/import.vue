<template>
  <NuxtLayout name="admin">
    <ElCard shadow="never">
      <template #header>
        <div class="card-header">
          <div class="card-title">视频批量上传</div>
        </div>
      </template>

      <ElForm label-width="120px" class="import-form">
        <ElFormItem label="JPEG 质量">
          <ElInputNumber v-model="form.quality" :min="1" :max="100" />
        </ElFormItem>

        <ElFormItem label="抽帧间隔">
          <ElInputNumber v-model="form.frameInterval" :min="1" />
        </ElFormItem>

        <ElFormItem label="目标宽度">
          <ElInputNumber v-model="form.targetWidth" :min="0" placeholder="0 表示不缩放" />
        </ElFormItem>

        <ElFormItem label="目标高度">
          <ElInputNumber v-model="form.targetHeight" :min="0" placeholder="0 表示不缩放" />
        </ElFormItem>

        <ElFormItem label="视频文件">
          <ElUpload
            ref="uploadRef"
            drag
            multiple
            :auto-upload="false"
            :on-change="handleFileChange"
            :on-remove="handleFileRemove"
            accept="video/*"
          >
            <ElIcon class="el-icon--upload"><UploadFilled /></ElIcon>
            <div class="el-upload__text">拖拽视频文件到此处，或<em>点击选择</em></div>
            <template #tip>
              <div class="el-upload__tip">支持批量上传，可选择多个视频文件</div>
            </template>
          </ElUpload>
        </ElFormItem>
        <ElFormItem>
          <ElSpace>
            <ElButton type="primary" :loading="uploading" :disabled="!selectedFiles.length" @click="startUpload">
              开始上传（{{ selectedFiles.length }} 个文件）
            </ElButton>
            <ElButton :disabled="uploading" @click="resetForm">重置</ElButton>
          </ElSpace>
        </ElFormItem>
      </ElForm>
    </ElCard>

    <ElCard v-if="tasks.length" shadow="never" class="mt16">
      <template #header>
        <div class="card-title">上传任务</div>
      </template>

      <ElTable :data="tasks" stripe>
        <ElTableColumn prop="fileName" label="文件名" min-width="200" />
        <ElTableColumn prop="status" label="状态" width="120">
          <template #default="{ row }">
            <ElTag :type="statusTagType(row.status)">{{ statusLabel(row.status) }}</ElTag>
          </template>
        </ElTableColumn>
        <ElTableColumn label="帧数" width="120">
          <template #default="{ row }">
            <span v-if="row.extractedCount != null">{{ row.extractedCount }} / {{ row.frameCount ?? '-' }}</span>
            <span v-else>-</span>
          </template>
        </ElTableColumn>
        <ElTableColumn label="时长" width="100">
          <template #default="{ row }">
            {{ row.durationSeconds != null ? `${row.durationSeconds.toFixed(1)}s` : '-' }}
          </template>
        </ElTableColumn>
        <ElTableColumn label="错误信息" min-width="200">
          <template #default="{ row }">
            <span v-if="row.errorMessage" class="error-text">{{ row.errorMessage }}</span>
            <span v-else>-</span>
          </template>
        </ElTableColumn>
        <ElTableColumn label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <ElButton
              v-if="row.status === 'processing'"
              type="danger"
              size="small"
              text
              @click="handleCancel(row)"
            >取消</ElButton>
          </template>
        </ElTableColumn>
      </ElTable>
    </ElCard>
  </NuxtLayout>
</template>
<script setup lang="ts">
import { UploadFilled } from '@element-plus/icons-vue'
import { ElMessage, type UploadInstance, type UploadProps } from 'element-plus'
import { reactive, ref } from 'vue'
import { useICVApi, type VideoProcessResponse } from '~/composables/useICVApi'

const api = useICVApi()
const uploadRef = ref<UploadInstance>()

const uploading = ref(false)
const selectedFiles = ref<File[]>([])

const form = reactive({
  quality: 70,
  frameInterval: 1,
  targetWidth: 0,
  targetHeight: 0,
})

interface UploadTask {
  fileName: string
  status: 'pending' | 'uploading' | 'processing' | 'completed' | 'failed' | 'cancelled'
  processId: number | null
  frameCount: number | null
  extractedCount: number | null
  durationSeconds: number | null
  errorMessage: string | null
}

const tasks = ref<UploadTask[]>([])

const handleFileChange: UploadProps['onChange'] = (uploadFile) => {
  if (uploadFile.raw) {
    selectedFiles.value.push(uploadFile.raw)
  }
}

const handleFileRemove: UploadProps['onRemove'] = (uploadFile) => {
  const idx = selectedFiles.value.findIndex(f => f.name === uploadFile.name && f.size === uploadFile.size)
  if (idx !== -1) selectedFiles.value.splice(idx, 1)
}

const startUpload = async () => {
  if (!selectedFiles.value.length) return

  uploading.value = true
  tasks.value = selectedFiles.value.map(f => ({
    fileName: f.name,
    status: 'pending',
    processId: null,
    frameCount: null,
    extractedCount: null,
    durationSeconds: null,
    errorMessage: null,
  }))
  const params = {
    quality: form.quality,
    frameInterval: form.frameInterval,
    targetWidth: form.targetWidth || undefined,
    targetHeight: form.targetHeight || undefined,
  }

  for (let i = 0; i < selectedFiles.value.length; i++) {
    const task = tasks.value[i]
    task.status = 'uploading'
    try {
      const result = await api.uploadVideoForProcessing(selectedFiles.value[i], params)
      task.processId = result.id
      task.status = result.status as UploadTask['status']
      task.frameCount = result.frame_count
      task.extractedCount = result.extracted_count
      task.durationSeconds = result.duration_seconds
    }
    catch (error: any) {
      task.status = 'failed'
      task.errorMessage = error?.message || '上传失败'
    }
  }

  uploading.value = false

  const failedCount = tasks.value.filter(t => t.status === 'failed').length
  if (failedCount === 0) {
    ElMessage.success(`${tasks.value.length} 个视频已提交处理`)
  }
  else {
    ElMessage.warning(`${tasks.value.length - failedCount} 个成功，${failedCount} 个失败`)
  }

  pollProcessingTasks()
}

let pollTimer: ReturnType<typeof setInterval> | null = null

const pollProcessingTasks = () => {
  if (pollTimer) clearInterval(pollTimer)

  pollTimer = setInterval(async () => {
    const activeTasks = tasks.value.filter(t => t.processId && t.status === 'processing')
    if (!activeTasks.length) {
      if (pollTimer) clearInterval(pollTimer)
      pollTimer = null
      return
    }

    for (const task of activeTasks) {
      try {
        const result = await api.getVideoProcess(task.processId!)
        task.status = result.status as UploadTask['status']
        task.frameCount = result.frame_count
        task.extractedCount = result.extracted_count
        task.durationSeconds = result.duration_seconds
        task.errorMessage = result.error_message
      }
      catch { /* 轮询失败静默忽略 */ }
    }
  }, 3000)
}

onBeforeUnmount(() => {
  if (pollTimer) clearInterval(pollTimer)
})

const handleCancel = async (task: UploadTask) => {
  if (!task.processId) return
  try {
    await api.cancelVideoProcess(task.processId)
    task.status = 'cancelled'
    ElMessage.success('已取消')
  }
  catch (error: any) {
    ElMessage.error(error?.message || '取消失败')
  }
}

const resetForm = () => {
  form.quality = 70
  form.frameInterval = 1
  form.targetWidth = 0
  form.targetHeight = 0
  selectedFiles.value = []
  tasks.value = []
  uploadRef.value?.clearFiles()
}

const statusTagType = (status: string) => {
  const map: Record<string, string> = {
    pending: 'info',
    uploading: 'warning',
    processing: 'warning',
    completed: 'success',
    failed: 'danger',
    cancelled: 'info',
  }
  return map[status] || 'info'
}

const statusLabel = (status: string) => {
  const map: Record<string, string> = {
    pending: '等待中',
    uploading: '上传中',
    processing: '处理中',
    completed: '已完成',
    failed: '失败',
    cancelled: '已取消',
  }
  return map[status] || status
}
</script>

<style scoped>
.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.card-title {
  font-weight: 700;
}

.import-form {
  max-width: 720px;
}

.mt16 {
  margin-top: 16px;
}

.error-text {
  color: var(--el-color-danger);
  font-size: 12px;
}
</style>
