<template>
  <div>
    <ElRow :gutter="16" class="mb16">
      <ElCol :span="12">
        <ElCard shadow="never">
          <template #header><div class="card-title">导入雷达文件</div></template>
          <ElForm label-width="110px">
            <ElFormItem label="最大包数">
              <ElInputNumber v-model="importForm.maxPackets" :min="0" />
            </ElFormItem>
            <ElFormItem label="文件">
              <ElUpload :auto-upload="false" :limit="1" @change="handleRadarFileChange">
                <template #trigger>
                  <ElButton>选择文件</ElButton>
                </template>
              </ElUpload>
            </ElFormItem>
            <ElFormItem>
              <ElButton type="primary" :loading="importLoading" @click="submitImport">开始导入</ElButton>
            </ElFormItem>
          </ElForm>
        </ElCard>
      </ElCol>

      <ElCol :span="12">
        <ElCard shadow="never">
          <template #header><div class="card-title">导入结果</div></template>
          <ElDescriptions :column="1" border>
            <ElDescriptionsItem label="Scan ID">{{ importResult?.scanId || '-' }}</ElDescriptionsItem>
            <ElDescriptionsItem label="Capture File">{{ importResult?.captureFile || '-' }}</ElDescriptionsItem>
            <ElDescriptionsItem label="Total Packets">{{ importResult?.totalPackets || '-' }}</ElDescriptionsItem>
            <ElDescriptionsItem label="Total Frames">{{ importResult?.totalFrames || '-' }}</ElDescriptionsItem>
            <ElDescriptionsItem label="Total Points">{{ importResult?.totalPoints || '-' }}</ElDescriptionsItem>
          </ElDescriptions>
        </ElCard>
      </ElCol>
    </ElRow>

    <ElCard shadow="never">
      <template #header><div class="card-title">激光雷达数据列表</div></template>

      <ElForm inline>
        <ElFormItem label="捕获文件">
          <ElInput v-model="query.captureFile" placeholder="capture 文件名" clearable />
        </ElFormItem>
        <ElFormItem label="开始时间">
          <ElDatePicker v-model="query.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="开始时间" />
        </ElFormItem>
        <ElFormItem label="结束时间">
          <ElDatePicker v-model="query.endTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="结束时间" />
        </ElFormItem>
        <ElFormItem>
          <ElButton type="primary" @click="loadSessions">查询</ElButton>
        </ElFormItem>
      </ElForm>

      <ElTable v-loading="loading" :data="sessions" style="width: 100%">
        <ElTableColumn prop="scanId" label="ScanID" width="100" />
        <ElTableColumn prop="captureFile" label="捕获文件" min-width="200" show-overflow-tooltip />
        <ElTableColumn prop="totalPackets" label="包数" width="100" />
        <ElTableColumn prop="totalFrames" label="帧数" width="100" />
        <ElTableColumn prop="totalPoints" label="点数" width="120" />
        <ElTableColumn prop="importTime" label="导入时间" min-width="180" />
        <ElTableColumn label="操作" width="240">
          <template #default="scope">
            <ElSpace>
              <ElButton link type="primary" @click="useSession(scope.row.scanId)">设为当前扫描</ElButton>
              <ElButton link @click="showDetail(scope.row.scanId)">查看详情</ElButton>
            </ElSpace>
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
    </ElCard>

    <ElDialog v-model="detailVisible" title="扫描详情" width="600px">
      <ElDescriptions :column="2" border>
        <ElDescriptionsItem label="Scan ID">{{ detail?.scanId || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Capture File">{{ detail?.captureFile || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Total Packets">{{ detail?.totalPackets || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Total Frames">{{ detail?.totalFrames || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Total Points">{{ detail?.totalPoints || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Import Time">{{ detail?.importTime || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="Start Time">{{ detail?.startTime || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="End Time">{{ detail?.endTime || '-' }}</ElDescriptionsItem>
      </ElDescriptions>
    </ElDialog>
  </div>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useICVApi } from '~/composables/useICVApi'

definePageMeta({
  layout: 'admin'
})

const api = useICVApi()
const router = useRouter()

// Import section
const importForm = reactive({
  maxPackets: 0
})
const importLoading = ref(false)
const radarImportFile = ref<File | null>(null)
const importResult = ref<any>(null)

const handleRadarFileChange = (uploadFile: any) => {
  radarImportFile.value = uploadFile?.raw || null
}

const submitImport = async () => {
  if (!radarImportFile.value) {
    ElMessage.warning('请先选择文件')
    return
  }

  importLoading.value = true
  try {
    importResult.value = await api.importLidarPcap(
      radarImportFile.value,
      importForm.maxPackets > 0 ? importForm.maxPackets : undefined
    )
    ElMessage.success('导入成功')
    await loadSessions()
  }
  catch (error: any) {
    ElMessage.error(error?.message || '导入失败')
  }
  finally {
    importLoading.value = false
  }
}

// Sessions list section
const loading = ref(false)
const sessions = ref<any[]>([])
const query = reactive({ captureFile: '', startTime: '', endTime: '' })
const pager = reactive({ page: 1, pageSize: 20, total: 0 })

const loadSessions = async () => {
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

const useSession = (scanId: number) => {
  router.push(`/admin/lidar/objects?scanId=${scanId}`)
  ElMessage.success('已设置当前扫描')
}

// Detail dialog section
const detailVisible = ref(false)
const detail = ref<any>(null)

const showDetail = async (scanId: number) => {
  try {
    detail.value = await api.getLidarScan(scanId)
    detailVisible.value = true
  }
  catch (error: any) {
    ElMessage.error(error?.message || '扫描详情加载失败')
  }
}

onMounted(loadSessions)
</script>

<style scoped>
.card-title {
  font-weight: 700;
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
