<template>
  <NuxtLayout name="admin">
    <ElCard shadow="never">
    <template #header>
      <div class="card-header">
        <div class="card-title">数据导出任务</div>
      </div>
    </template>

    <ElForm label-width="120px" class="export-form">
      <ElFormItem label="任务名称">
        <ElInput v-model="form.taskName" placeholder="例如：毫米波日报导出" clearable />
      </ElFormItem>

      <ElFormItem label="数据类型">
        <ElSelect v-model="form.dataType" placeholder="请选择数据类型" @change="handleDataTypeChange">
          <ElOption label="GNSS" value="gnss" />
          <ElOption label="激光雷达" value="lidar" />
          <ElOption label="毫米波" value="mmwave" />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="开始时间">
        <ElDatePicker v-model="form.startTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="开始时间" clearable />
      </ElFormItem>

      <ElFormItem label="结束时间">
        <ElDatePicker v-model="form.endTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="结束时间" clearable />
      </ElFormItem>

      <ElFormItem label="导出字段">
        <ElSelect v-model="form.fields" multiple filterable collapse-tags collapse-tags-tooltip style="width: 100%" placeholder="选择导出字段">
          <ElOption v-for="field in currentFieldOptions" :key="field" :label="field" :value="field" />
        </ElSelect>
      </ElFormItem>

      <ElFormItem label="sourceTable" v-if="form.dataType === 'mmwave'">
        <ElInput v-model="form.sourceTable" placeholder="例如：tbl_mm_wave_object" clearable />
      </ElFormItem>

      <ElFormItem label="timeColumn" v-if="form.dataType === 'mmwave'">
        <ElInput v-model="form.timeColumn" placeholder="例如：timestamp" clearable />
      </ElFormItem>

      <ElFormItem label="批大小">
        <ElInputNumber v-model="form.batchSize" :min="100" :step="100" />
      </ElFormItem>

      <ElFormItem>
        <ElSpace>
          <ElButton type="primary" :loading="creating" @click="createTask">创建导出任务</ElButton>
          <ElButton :disabled="!currentTaskId" :loading="refreshing" @click="refreshTask">刷新任务状态</ElButton>
          <ElButton
            type="success"
            :disabled="!task || task.status !== 'COMPLETED'"
            :loading="downloading"
            @click="downloadTaskFile"
          >下载 CSV</ElButton>
        </ElSpace>
      </ElFormItem>
    </ElForm>

    <ElAlert
      v-if="task"
      :title="`任务 #${task.id}（${task.status}）`"
      :type="alertType"
      :closable="false"
      show-icon
      class="mt16"
    >
      <template #default>
        <div>任务名称: {{ task.taskName }}</div>
        <div>数据类型: {{ task.dataType }}</div>
        <div>时间范围: {{ task.startTime }} ~ {{ task.endTime }}</div>
        <div>导出字段: {{ task.fields.join(', ') }}</div>
        <div v-if="task.fileName">文件名: {{ task.fileName }}</div>
        <div v-if="task.errorMessage">错误信息: {{ task.errorMessage }}</div>
      </template>
    </ElAlert>
    </ElCard>
  </NuxtLayout>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { computed, onBeforeUnmount, reactive, ref } from 'vue'
import { useICVApi, type ExportTaskResponse } from '~/composables/useICVApi'

const api = useICVApi()

const FIELD_PRESETS: Record<'gnss' | 'lidar' | 'mmwave', string[]> = {
  gnss: ['id', 'timestamp', 'latitude', 'longitude', 'altitude', 'heading', 'pitch', 'roll', 'created_at'],
  lidar: ['id', 'capture_file', 'motor_rpm', 'echo_mode', 'imported_packets', 'imported_frames', 'imported_points', 'created_at'],
  mmwave: ['id', 'scan_id', 'timestamp', 'meas_counter', 'object_id', 'dist_long', 'dist_lat', 'vrel_long', 'vrel_lat', 'rcs'],
}

const form = reactive({
  taskName: '',
  dataType: 'gnss' as 'gnss' | 'lidar' | 'mmwave',
  sourceTable: '',
  timeColumn: '',
  fields: [...FIELD_PRESETS.gnss],
  startTime: '',
  endTime: '',
  batchSize: 1000,
})

const creating = ref(false)
const refreshing = ref(false)
const downloading = ref(false)
const currentTaskId = ref<number | null>(null)
const task = ref<ExportTaskResponse | null>(null)

let pollingTimer: ReturnType<typeof setInterval> | null = null

const currentFieldOptions = computed(() => FIELD_PRESETS[form.dataType])

const alertType = computed(() => {
  if (!task.value)
    return 'info'
  if (task.value.status === 'COMPLETED')
    return 'success'
  if (task.value.status === 'FAILED')
    return 'error'
  return 'info'
})

const handleDataTypeChange = (value: 'gnss' | 'lidar' | 'mmwave') => {
  form.fields = [...FIELD_PRESETS[value]]
  if (value === 'mmwave') {
    form.sourceTable = 'tbl_mm_wave_object'
    form.timeColumn = 'timestamp'
  }
  else {
    form.sourceTable = ''
    form.timeColumn = ''
  }
}

const createTask = async () => {
  if (!form.taskName.trim()) {
    ElMessage.warning('请填写任务名称')
    return
  }

  if (!form.startTime || !form.endTime) {
    ElMessage.warning('请填写开始和结束时间')
    return
  }

  if (!form.fields.length) {
    ElMessage.warning('请至少选择一个导出字段')
    return
  }

  if (form.dataType === 'mmwave' && (!form.sourceTable.trim() || !form.timeColumn.trim())) {
    ElMessage.warning('毫米波导出需要 sourceTable 和 timeColumn')
    return
  }

  creating.value = true
  try {
    const payload: any = {
      taskName: form.taskName,
      dataType: form.dataType,
      fields: form.fields,
      startTime: form.startTime,
      endTime: form.endTime,
      batchSize: form.batchSize,
    }

    if (form.dataType === 'mmwave') {
      payload.sourceTable = form.sourceTable.trim()
      payload.timeColumn = form.timeColumn.trim()
    }

    const created = await api.createExportTask(payload)
    task.value = created
    currentTaskId.value = created.id
    ElMessage.success(`导出任务创建成功（ID: ${created.id}）`)
    startPolling()
  }
  catch (error: any) {
    ElMessage.error(error?.message || '创建导出任务失败')
  }
  finally {
    creating.value = false
  }
}

const refreshTask = async () => {
  if (!currentTaskId.value)
    return

  refreshing.value = true
  try {
    const latest = await api.getExportTask(currentTaskId.value)
    task.value = latest
    if (latest.status === 'COMPLETED' || latest.status === 'FAILED') {
      stopPolling()
    }
  }
  catch (error: any) {
    ElMessage.error(error?.message || '查询任务状态失败')
  }
  finally {
    refreshing.value = false
  }
}

const startPolling = () => {
  stopPolling()
  pollingTimer = setInterval(() => {
    refreshTask()
  }, 2000)
}

const stopPolling = () => {
  if (!pollingTimer)
    return
  clearInterval(pollingTimer)
  pollingTimer = null
}

const downloadTaskFile = async () => {
  if (!task.value || task.value.status !== 'COMPLETED') {
    ElMessage.warning('任务尚未完成，无法下载')
    return
  }

  downloading.value = true
  try {
    const blob = await api.downloadExportTask(task.value.id)
    const objectUrl = URL.createObjectURL(blob)
    const anchor = document.createElement('a')
    anchor.href = objectUrl
    anchor.download = task.value.fileName || `export-${task.value.id}.csv`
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
    downloading.value = false
  }
}

onBeforeUnmount(() => {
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

.export-form {
  max-width: 900px;
}

.mt16 {
  margin-top: 16px;
}
</style>
