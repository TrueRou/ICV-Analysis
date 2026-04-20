<template>
  <ElRow :gutter="16" class="import-page">
    <ElCol :xs="24" :md="12">
      <ElCard shadow="never" class="mb16">
        <template #header>
          <div class="card-header">
            <div class="card-title">视频处理任务</div>
            <ElButton text @click="refreshList">刷新列表</ElButton>
          </div>
        </template>

        <ElForm label-width="180px" class="import-form">
          <ElFormItem label="视频文件">
            <ElUpload
              ref="uploadRef"
              drag
              :auto-upload="false"
              :limit="1"
              accept="video/*,.mp4,.mov,.avi,.mkv"
              :on-change="handleFileChange"
              :on-remove="handleFileRemove"
            >
              <ElIcon class="el-icon--upload"><UploadFilled /></ElIcon>
              <div class="el-upload__text">拖拽视频到此处，或<em>点击上传</em></div>
            </ElUpload>
          </ElFormItem>

          <ElFormItem label="文件修改时间（秒）">
            <ElInputNumber
              v-model="form.fileMtime"
              :min="0"
              :step="1"
              :precision="0"
              controls-position="right"
              class="w-full"
            />
            <div class="field-tip">默认自动读取文件 lastModified 并转换为秒级时间戳</div>
          </ElFormItem>

          <ElFormItem label="JPEG 压缩质量">
            <ElInputNumber v-model="form.quality" :min="1" :max="100" :step="1" />
          </ElFormItem>

          <ElFormItem label="抽帧间隔">
            <ElInputNumber v-model="form.frameInterval" :min="1" :step="1" />
          </ElFormItem>

          <ElFormItem label="目标宽度（可选）">
            <ElInputNumber v-model="form.targetWidth" :min="1" :step="1" :controls="true" />
          </ElFormItem>

          <ElFormItem label="目标高度（可选）">
            <ElInputNumber v-model="form.targetHeight" :min="1" :step="1" :controls="true" />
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
          <div class="card-title">最近一次提交结果</div>
        </template>
        <ElDescriptions :column="1" border>
          <ElDescriptionsItem label="任务 ID">{{ latestProcess?.id ?? '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="原始文件名">{{ latestProcess?.original_name ?? '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="任务状态">
            <ElTag :type="statusTagType(latestProcess?.status)">{{ latestProcess?.status || '-' }}</ElTag>
          </ElDescriptionsItem>
          <ElDescriptionsItem label="抽帧总数">{{ latestProcess?.frame_count ?? '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="已提取帧">{{ latestProcess?.extracted_count ?? '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="错误信息">{{ latestProcess?.error_message || '-' }}</ElDescriptionsItem>
        </ElDescriptions>
      </ElCard>
    </ElCol>

    <ElCol :xs="24" :md="12">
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
          <ElTableColumn label="操作" width="180" fixed="right">
            <template #default="{ row }">
              <ElSpace>
                <ElButton text type="primary" @click="loadDetail(row.id)">详情</ElButton>
                <ElButton
                  text
                  type="danger"
                  :disabled="!canCancel(row.status)"
                  :loading="cancelingId === row.id"
                  @click="cancel(row.id)"
                >取消</ElButton>
              </ElSpace>
            </template>
          </ElTableColumn>
        </ElTable>
      </ElCard>
    </ElCol>
  </ElRow>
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
const cancelingId = ref<number | null>(null)

const selectedFile = ref<File | null>(null)
const latestProcess = ref<VideoProcessPublic | null>(null)
const processes = ref<VideoProcessPublic[]>([])
const statusFilter = ref<string>('')
const pollingId = ref<ReturnType<typeof setInterval> | null>(null)

const form = reactive({
  fileMtime: undefined as number | undefined,
  quality: 70,
  frameInterval: 1,
  targetWidth: undefined as number | undefined,
  targetHeight: undefined as number | undefined,
})

const toUnixSeconds = (ms?: number) => {
  if (!ms)
    return undefined
  return Math.floor(ms / 1000)
}

const handleFileChange: UploadProps['onChange'] = (uploadFile) => {
  selectedFile.value = uploadFile.raw || null
  if (selectedFile.value) {
    form.fileMtime = toUnixSeconds(selectedFile.value.lastModified)
  }
}

const handleFileRemove: UploadProps['onRemove'] = () => {
  selectedFile.value = null
  form.fileMtime = undefined
}

const canCancel = (status?: string) => {
  return status === 'PENDING' || status === 'RUNNING'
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
  if (pollingId.value) {
    clearInterval(pollingId.value)
    pollingId.value = null
  }
}

const startPolling = (processId: number) => {
  stopPolling()
  pollingId.value = setInterval(async () => {
    try {
      const detail = await api.getVideoProcess(processId)
      latestProcess.value = detail
      await refreshList()
      if (isTerminalStatus(detail.status)) {
        stopPolling()
      }
    }
    catch {
      stopPolling()
    }
  }, 2000)
}

const submit = async () => {
  if (!selectedFile.value) {
    ElMessage.warning('请先选择视频文件')
    return
  }

  submitting.value = true
  try {
    latestProcess.value = await api.createVideoProcess({
      file: selectedFile.value,
      fileMtime: form.fileMtime,
      quality: form.quality,
      frameInterval: form.frameInterval,
      targetWidth: form.targetWidth,
      targetHeight: form.targetHeight,
    })
    ElMessage.success('已创建视频处理任务')
    await refreshList()
    if (latestProcess.value?.id && !isTerminalStatus(latestProcess.value.status)) {
      startPolling(latestProcess.value.id)
    }
  }
  catch (error: any) {
    ElMessage.error(error?.message || '创建视频处理任务失败')
  }
  finally {
    submitting.value = false
  }
}

const loadDetail = async (processId: number) => {
  try {
    latestProcess.value = await api.getVideoProcess(processId)
    if (latestProcess.value?.id && !isTerminalStatus(latestProcess.value.status)) {
      startPolling(latestProcess.value.id)
    }
  }
  catch (error: any) {
    ElMessage.error(error?.message || '获取任务详情失败')
  }
}

const cancel = async (processId: number) => {
  cancelingId.value = processId
  try {
    latestProcess.value = await api.cancelVideoProcess(processId)
    ElMessage.success('任务已取消')
    stopPolling()
    await refreshList()
  }
  catch (error: any) {
    ElMessage.error(error?.message || '取消任务失败')
  }
  finally {
    cancelingId.value = null
  }
}

const resetForm = () => {
  selectedFile.value = null
  form.fileMtime = undefined
  form.quality = 70
  form.frameInterval = 1
  form.targetWidth = undefined
  form.targetHeight = undefined
  latestProcess.value = null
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
