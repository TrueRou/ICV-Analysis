<template>
  <ElCard shadow="never">
    <template #header>
      <div class="card-header">
        <div class="card-title">激光雷达数据列表</div>
        <ElButton v-if="canImport" @click="router.push('/admin/lidar/import')">前往数据导入</ElButton>
      </div>
    </template>

      <ElForm inline class="filter-form">
        <ElFormItem label="捕获文件">
          <ElInput v-model="query.captureFile" placeholder="capture 文件名" clearable />
        </ElFormItem>
        <ElFormItem label="开始时间">
          <ElDatePicker v-model="query.startTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="开始时间" clearable />
        </ElFormItem>
        <ElFormItem label="结束时间">
          <ElDatePicker v-model="query.endTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="结束时间" clearable />
        </ElFormItem>
        <ElFormItem>
          <ElSpace>
            <ElButton type="primary" @click="onSearch">查询</ElButton>
            <ElButton @click="resetFilters">重置</ElButton>
            <ElButton :loading="exportingMode === 'summary'" @click="exportByMode('summary')">导出数据</ElButton>
            <ElButton type="success" plain :loading="exportingMode === 'detail'" @click="exportByMode('detail')">导出整表</ElButton>
          </ElSpace>
        </ElFormItem>
      </ElForm>

      <ElTable v-loading="loading" :data="sessions" border stripe style="width: 100%">
        <ElTableColumn prop="id" label="ScanID" width="100" />
        <ElTableColumn prop="captureFile" label="捕获文件" min-width="200" show-overflow-tooltip />
        <ElTableColumn prop="importedPackets" label="包数" width="100" />
        <ElTableColumn prop="importedFrames" label="帧数" width="100" />
        <ElTableColumn prop="importedPoints" label="点数" width="120" />
        <ElTableColumn prop="createdAt" label="导入时间" min-width="180" />
        <ElTableColumn label="功能菜单" width="130" fixed="right">
          <template #default="scope">
            <ElDropdown @command="(command: string) => handleCommand(command, scope.row.id)">
              <ElButton link type="primary">操作</ElButton>
              <template #dropdown>
                <ElDropdownMenu>
                  <ElDropdownItem command="detail">查看详情</ElDropdownItem>
                  <ElDropdownItem command="delete" disabled>删除（待开放）</ElDropdownItem>
                </ElDropdownMenu>
              </template>
            </ElDropdown>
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
          @change="loadSessions"
        />
      </div>

    <ElDialog v-model="detailVisible" title="扫描详情" width="600px">
      <ElDescriptions :column="2" border>
        <ElDescriptionsItem label="Scan ID">{{ detail?.id || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Capture File">{{ detail?.captureFile || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Imported Packets">{{ detail?.importedPackets || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Imported Frames">{{ detail?.importedFrames || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Imported Points">{{ detail?.importedPoints || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Motor RPM">{{ detail?.motorRpm || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Echo Mode">{{ detail?.echoMode || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Created At">{{ detail?.createdAt || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Started At">{{ detail?.startedAt || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Ended At">{{ detail?.endedAt || '-' }}</ElDescriptionsItem>
      </ElDescriptions>
    </ElDialog>
  </ElCard>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useICVApi, type ExportMode } from '~/composables/useICVApi'

definePageMeta({
  layout: 'admin'
})

const api = useICVApi()
const router = useRouter()
const auth = useAuth()
const canImport = computed(() => {
  if (!auth.access.value)
    return true
  return auth.hasPermission('laser:import')
})

// Sessions list section
const loading = ref(false)
const sessions = ref<any[]>([])
const query = reactive({ captureFile: '', startTime: '', endTime: '' })
const pager = reactive({ page: 1, pageSize: 20, total: 0 })
const exportingMode = ref<ExportMode | null>(null)

const LIDAR_SCAN_FIELDS: Record<ExportMode, string[]> = {
  summary: ['id', 'capture_file', 'motor_rpm', 'echo_mode', 'imported_packets', 'imported_frames', 'imported_points', 'created_at'],
  detail: ['id', 'capture_file', 'motor_rpm', 'echo_mode', 'horizontal_correction_a1_deg', 'horizontal_correction_a2_deg', 'horizontal_correction_a3_deg', 'horizontal_correction_a4_deg', 'imported_packets', 'imported_frames', 'imported_points', 'observed_difop_packets', 'started_at', 'ended_at', 'created_at']
}

const loadSessions = async () => {
  if ((query.startTime && !query.endTime) || (!query.startTime && query.endTime)) {
    ElMessage.warning('请同时填写开始和结束时间')
    return
  }

  loading.value = true
  try {
    const data = await api.listLidarScans({
      captureFile: query.captureFile || undefined,
      startTime: query.startTime || undefined,
      endTime: query.endTime || undefined,
      page: pager.page,
      pageSize: pager.pageSize
    })
    sessions.value = data.items || []
    pager.total = data.total || 0
  }
  catch (error: any) {
    ElMessage.error(error?.message || '扫描记录加载失败')
  }
  finally {
    loading.value = false
  }
}

const onSearch = async () => {
  pager.page = 1
  await loadSessions()
}

const resetFilters = async () => {
  query.captureFile = ''
  query.startTime = ''
  query.endTime = ''
  pager.page = 1
  await loadSessions()
}

// Detail dialog section
const detailVisible = ref(false)
const detail = ref<any>(null)

const handleCommand = async (command: string, scanId: number) => {
  if (command === 'detail') {
    await showDetail(scanId)
    return
  }

  if (command === 'delete') {
    ElMessage.info('删除功能待后端接口开放')
  }
}

const showDetail = async (scanId: number) => {
  try {
    detail.value = await api.getLidarScan(scanId)
    detailVisible.value = true
  }
  catch (error: any) {
    ElMessage.error(error?.message || '扫描详情加载失败')
  }
}

const waitForTaskCompletion = async (taskId: number) => {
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

const triggerDownload = async (taskId: number, fallbackName: string) => {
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

const exportByMode = async (mode: ExportMode) => {
  if ((query.startTime && !query.endTime) || (!query.startTime && query.endTime)) {
    ElMessage.warning('导出前请同时填写开始和结束时间')
    return
  }

  exportingMode.value = mode
  try {
    const created = await api.createExportTask({
      taskName: `lidar-scan-${mode}-${new Date().toISOString()}`,
      dataType: 'lidar',
      dataset: 'lidar.scan',
      mode,
      fields: LIDAR_SCAN_FIELDS[mode],
      startTime: query.startTime || undefined,
      endTime: query.endTime || undefined,
      filters: {
        captureFile: query.captureFile || undefined,
        startTime: query.startTime || undefined,
        endTime: query.endTime || undefined,
      },
    })

    ElMessage.success(`导出任务已创建（#${created.id}），正在后台处理...`)
    const completed = await waitForTaskCompletion(created.id)
    await triggerDownload(completed.id, completed.fileName || `lidar-scan-${mode}.csv`)
    ElMessage.success('导出完成，已开始下载')
  }
  catch (error: any) {
    ElMessage.error(error?.message || '导出失败')
  }
  finally {
    exportingMode.value = null
  }
}

onMounted(loadSessions)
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

.filter-form {
  margin-bottom: 8px;
}

.mb16 {
  margin-bottom: 16px;
}

.pagination-wrap {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
