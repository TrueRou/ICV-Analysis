<template>
  <ElCard shadow="never">
    <template #header>
      <div class="card-header">
        <div class="card-title">激光雷达点数据</div>
        <ElButton @click="router.push('/admin/lidar/list')">返回数据列表</ElButton>
      </div>
    </template>

    <ElForm inline class="filter-form">
      <ElFormItem label="ScanID">
        <ElInputNumber v-model="query.scanId" :min="1" :controls="false" />
      </ElFormItem>
      <ElFormItem label="FrameID">
        <ElInputNumber v-model="query.frameId" :min="1" :controls="false" />
      </ElFormItem>
      <ElFormItem label="通道">
        <ElInputNumber v-model="query.channelIndex" :min="0" :controls="false" />
      </ElFormItem>
      <ElFormItem label="开始时间">
        <ElDatePicker v-model="query.startTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="开始时间" />
      </ElFormItem>
      <ElFormItem label="结束时间">
        <ElDatePicker v-model="query.endTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" placeholder="结束时间" />
      </ElFormItem>
      <ElFormItem>
        <ElSpace>
          <ElButton type="primary" @click="onSearch">查询</ElButton>
          <ElButton @click="resetFilters">重置</ElButton>
        </ElSpace>
      </ElFormItem>
    </ElForm>

    <ElTable v-loading="loading" :data="records" border stripe style="width: 100%">
      <ElTableColumn prop="realTimestampUs" label="时间" min-width="120" />
      <ElTableColumn prop="id" label="PointID" width="110" />
      <ElTableColumn prop="frameId" label="FrameID" width="110" />
      <ElTableColumn prop="distanceMeters" :formatter="formatDecimal" label="距离(m)" width="120" />
      <ElTableColumn prop="intensity" label="反射率" width="110" />
      <ElTableColumn prop="xxMeters" :formatter="formatDecimal" label="X(m)" width="120" />
      <ElTableColumn prop="yyMeters" :formatter="formatDecimal" label="Y(m)" width="120" />
      <ElTableColumn prop="zzMeters" :formatter="formatDecimal" label="Z(m)" width="120" />
      <ElTableColumn label="功能菜单" width="120" fixed="right">
        <template #default="scope">
          <ElButton link type="primary" @click="router.push(`/admin/lidar/frames?scanId=${scope.row.scanId}`)">查看帧数据</ElButton>
        </template>
      </ElTableColumn>
    </ElTable>

    <div class="pagination-wrap">
      <ElPagination
        v-model:current-page="query.page"
        v-model:page-size="query.pageSize"
        :total="total"
        :page-sizes="[20, 50, 100]"
        layout="total, sizes, prev, pager, next"
        @change="loadData"
      />
    </div>
  </ElCard>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useICVApi } from '~/composables/useICVApi'

definePageMeta({
  layout: 'admin'
})

const api = useICVApi()
const route = useRoute()
const router = useRouter()

const loading = ref(false)
const records = ref<any[]>([])
const total = ref(0)

const query = reactive<any>({
  scanId: route.query.scanId ? Number(route.query.scanId) : undefined,
  frameId: undefined,
  channelIndex: undefined,
  startTime: '',
  endTime: '',
  page: 1,
  pageSize: 20
})

watch(() => route.query.scanId, (id) => {
  if (id)
    query.scanId = Number(id)
}, { immediate: true })

watch(() => route.query.frameId, (id) => {
  if (id)
    query.frameId = Number(id)
}, { immediate: true })

const formatDecimal = (row: any, column: any, value: any) => {
  return Number(value).toFixed(3)
}

const loadData = async () => {
  if (!query.scanId) {
    ElMessage.warning('请填写 ScanID')
    return
  }

  loading.value = true
  try {
    const data = await api.listLidarPoints({
      scanId: query.scanId ? Number(query.scanId) : undefined,
      frameId: query.frameId ? Number(query.frameId) : undefined,
      channelIndex: query.channelIndex ?? undefined,
      startTime: query.startTime || undefined,
      endTime: query.endTime || undefined,
      page: query.page,
      pageSize: query.pageSize
    })
    records.value = data.items || []
    total.value = data.total || 0
  }
  catch (error: any) {
    ElMessage.error(error?.message || '点数据加载失败')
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
  query.frameId = undefined
  query.channelIndex = undefined
  query.startTime = ''
  query.endTime = ''
  query.page = 1
  await loadData()
}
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
