<template>
  <ElCard shadow="never">
    <template #header>
      <div class="card-header">
        <div class="card-title">GNSS 数据列表</div>
        <ElSpace>
          <ElButton @click="router.push('/admin/gnss/import')">前往数据导入</ElButton>
          <ElPopconfirm title="确认清空全部 GNSS 数据？" @confirm="clearAll">
            <template #reference>
              <ElButton type="danger" plain :loading="clearing">清空全部</ElButton>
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
          <ElButton type="primary" :loading="loading" @click="onSearch">查询</ElButton>
          <ElButton @click="resetFilters">重置</ElButton>
        </ElSpace>
      </ElFormItem>
    </ElForm>

    <ElTable v-loading="loading" :data="records" border stripe style="width: 100%">
      <ElTableColumn prop="id" label="ID" min-width="100" />
      <ElTableColumn prop="createdAt" label="时间" min-width="180" />
      <ElTableColumn prop="latitude" label="纬度" min-width="140" />
      <ElTableColumn prop="longitude" label="经度" min-width="140" />
      <ElTableColumn prop="altitude" label="高度" min-width="120" />
      <ElTableColumn label="功能菜单" width="120" fixed="right">
        <template #default="scope">
          <ElButton link type="primary" @click="showDetail(scope.row.id)">查看</ElButton>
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
        <ElDescriptionsItem label="ID">{{ detail?.id || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="创建时间">{{ detail?.createdAt || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="时间戳">{{ detail?.timestamp || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="GPS Week">{{ detail?.gpsWeek ?? '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="GPS Time">{{ detail?.gpsTime ?? '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="纬度">{{ detail?.latitude ?? '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="经度">{{ detail?.longitude ?? '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="高度">{{ detail?.altitude ?? '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="状态">{{ detail?.status || '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="航向角">{{ detail?.heading ?? '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="俯仰角">{{ detail?.pitch ?? '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="横滚角">{{ detail?.roll ?? '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="东向速度">{{ detail?.ve ?? '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="北向速度">{{ detail?.vn ?? '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="天向速度">{{ detail?.vu ?? '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="车辆速度">{{ detail?.v ?? '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="主天线卫星数">{{ detail?.nsv1 ?? '-' }}</ElDescriptionsItem>
        <ElDescriptionsItem label="副天线卫星数">{{ detail?.nsv2 ?? '-' }}</ElDescriptionsItem>
      </ElDescriptions>
    </ElDialog>
  </ElCard>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useICVApi, type GnssData } from '~/composables/useICVApi'

definePageMeta({
  layout: 'admin'
})

const api = useICVApi()
const router = useRouter()
const loading = ref(false)
const clearing = ref(false)
const records = ref<GnssData[]>([])
const allRecords = ref<GnssData[]>([])
const query = reactive({
  startTime: '',
  endTime: '',
  page: 1,
  pageSize: 20,
  total: 0
})

const detailVisible = ref(false)
const detail = ref<GnssData | null>(null)

const refreshPage = () => {
  const start = (query.page - 1) * query.pageSize
  records.value = allRecords.value.slice(start, start + query.pageSize)
}

const loadData = async () => {
  if ((query.startTime && !query.endTime) || (!query.startTime && query.endTime)) {
    ElMessage.warning('请同时填写开始和结束时间')
    return
  }

  loading.value = true
  try {
    allRecords.value = query.startTime && query.endTime
      ? await api.listGnssDataByTimeRange(query.startTime, query.endTime)
      : await api.listAllGnssData()
    query.total = allRecords.value.length
    refreshPage()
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

const onSearch = async () => {
  query.page = 1
  await loadData()
}

const resetFilters = async () => {
  query.startTime = ''
  query.endTime = ''
  query.page = 1
  await loadData()
}

const showDetail = async (id: number) => {
  try {
    detail.value = await api.getGnssDataById(id)
    detailVisible.value = true
  }
  catch (error: any) {
    ElMessage.error(error?.message || 'GNSS 详情加载失败')
  }
}

const clearAll = async () => {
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
