<template>
  <NuxtLayout name="admin">
    <ElCard shadow="never">
    <template #header>
      <div class="card-header">
        <div class="card-title">毫米波目标对象列表</div>
        <ElButton @click="router.push('/admin/mmwave/list')">返回扫描列表</ElButton>
      </div>
    </template>

    <ElForm inline class="filter-form">
      <ElFormItem label="ScanID">
        <ElInputNumber v-model="query.scanId" :min="1" :controls="false" />
      </ElFormItem>
      <ElFormItem label="起始计数">
        <ElInputNumber v-model="query.measCounterStart" :min="0" :controls="false" />
      </ElFormItem>
      <ElFormItem label="结束计数">
        <ElInputNumber v-model="query.measCounterEnd" :min="0" :controls="false" />
      </ElFormItem>
      <ElFormItem>
        <ElSpace>
          <ElButton type="primary" @click="onSearch">查询</ElButton>
          <ElButton @click="resetFilters">重置</ElButton>
        </ElSpace>
      </ElFormItem>
    </ElForm>

    <ElTable v-loading="loading" :data="records" border stripe style="width: 100%">
      <ElTableColumn prop="timestamp" label="时间" min-width="180" />
      <ElTableColumn prop="id" label="ID" width="100" />
      <ElTableColumn prop="measCounter" label="测量周期" width="110" />
      <ElTableColumn prop="objectId" label="目标ID" width="100" />
      <ElTableColumn prop="distLong" label="纵向距离(m)" width="130" />
      <ElTableColumn prop="distLat" label="横向距离(m)" width="130" />
      <ElTableColumn prop="vrelLong" label="纵向速度(m/s)" width="140" />
      <ElTableColumn prop="vrelLat" label="横向速度(m/s)" width="140" />
      <ElTableColumn prop="rcs" label="RCS" width="100" />
      <ElTableColumn prop="objectClass" label="分类" width="90" />
      <ElTableColumn prop="collisionWarning" label="预警" width="90" />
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
  </NuxtLayout>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useICVApi, type MillimeterWaveLidarFrameResponse } from '~/composables/useICVApi'

const api = useICVApi()
const route = useRoute()
const router = useRouter()

const loading = ref(false)
const records = ref<MillimeterWaveLidarFrameResponse[]>([])
const total = ref(0)

const query = reactive({
  scanId: route.query.scanId ? Number(route.query.scanId) : undefined as number | undefined,
  measCounterStart: undefined as number | undefined,
  measCounterEnd: undefined as number | undefined,
  page: 1,
  pageSize: 20,
})

watch(() => route.query.scanId, (id) => {
  if (id)
    query.scanId = Number(id)
}, { immediate: true })

const loadData = async () => {
  if (!query.scanId) {
    ElMessage.warning('请填写 ScanID')
    return
  }

  loading.value = true
  try {
    const data = await api.listMillimeterWaveFrames({
      scanId: query.scanId,
      measCounterStart: query.measCounterStart,
      measCounterEnd: query.measCounterEnd,
      page: query.page,
      pageSize: query.pageSize,
    })
    records.value = data.items || []
    total.value = data.total || 0
  }
  catch (error: any) {
    ElMessage.error(error?.message || '毫米波目标对象加载失败')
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
  query.measCounterStart = undefined
  query.measCounterEnd = undefined
  query.page = 1
  await loadData()
}

onMounted(() => {
  if (query.scanId) {
    loadData()
  }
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

.filter-form {
  margin-bottom: 8px;
}

.pagination-wrap {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
