<template>
  <NuxtLayout name="admin">
    <ElCard shadow="never">
    <template #header>
      <div class="card-header">
        <div class="card-title">毫米波扫描记录</div>
        <ElButton @click="router.push('/admin/mmwave/import')">前往数据导入</ElButton>
      </div>
    </template>

    <ElForm inline class="filter-form">
      <ElFormItem label="文件名">
        <ElInput v-model="query.fileName" placeholder="导入文件名" clearable />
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
        </ElSpace>
      </ElFormItem>
    </ElForm>

    <ElTable v-loading="loading" :data="records" border stripe style="width: 100%">
      <ElTableColumn prop="id" label="ScanID" width="100" />
      <ElTableColumn prop="fileName" label="文件名" min-width="220" show-overflow-tooltip />
      <ElTableColumn prop="sensorId" label="SensorID" width="110" />
      <ElTableColumn prop="totalFrames" label="总帧数" width="120" />
      <ElTableColumn prop="objectsStored" label="入库目标数" width="130" />
      <ElTableColumn prop="status" label="状态" width="120" />
      <ElTableColumn prop="createdAt" label="导入时间" min-width="180" />
      <ElTableColumn label="功能菜单" width="120" fixed="right">
        <template #default="scope">
          <ElButton link type="primary" @click="router.push(`/admin/mmwave/frames?scanId=${scope.row.id}`)">查看目标</ElButton>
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
        @change="loadData"
      />
    </div>
    </ElCard>
  </NuxtLayout>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useICVApi, type MillimeterWaveLidarScanResponse } from '~/composables/useICVApi'

const api = useICVApi()
const router = useRouter()

const loading = ref(false)
const records = ref<MillimeterWaveLidarScanResponse[]>([])
const query = reactive({
  fileName: '',
  startTime: '',
  endTime: '',
})
const pager = reactive({
  page: 1,
  pageSize: 20,
  total: 0,
})

const loadData = async () => {
  if ((query.startTime && !query.endTime) || (!query.startTime && query.endTime)) {
    ElMessage.warning('请同时填写开始和结束时间')
    return
  }

  loading.value = true
  try {
    const data = await api.listMillimeterWaveScans({
      fileName: query.fileName || undefined,
      startTime: query.startTime || undefined,
      endTime: query.endTime || undefined,
      page: pager.page,
      pageSize: pager.pageSize,
    })
    records.value = data.items || []
    pager.total = data.total || 0
  }
  catch (error: any) {
    ElMessage.error(error?.message || '毫米波扫描记录加载失败')
  }
  finally {
    loading.value = false
  }
}

const onSearch = async () => {
  pager.page = 1
  await loadData()
}

const resetFilters = async () => {
  query.fileName = ''
  query.startTime = ''
  query.endTime = ''
  pager.page = 1
  await loadData()
}

onMounted(loadData)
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

.pagination-wrap {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
