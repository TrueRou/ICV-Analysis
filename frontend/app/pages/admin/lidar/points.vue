<template>
  <ElCard shadow="never">
    <template #header><div class="card-title">激光雷达点数据</div></template>

    <ElForm inline>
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
        <ElDatePicker v-model="query.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="开始时间" />
      </ElFormItem>
      <ElFormItem label="结束时间">
        <ElDatePicker v-model="query.endTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="结束时间" />
      </ElFormItem>
      <ElFormItem>
        <ElButton type="primary" @click="loadData">查询</ElButton>
      </ElFormItem>
    </ElForm>

    <ElTable v-loading="loading" :data="records" style="width: 100%">
      <ElTableColumn prop="timestamp" label="时间" min-width="180" />
      <ElTableColumn prop="pointId" label="PointID" width="110" />
      <ElTableColumn prop="frameId" label="FrameID" width="110" />
      <ElTableColumn prop="distance" label="距离" width="110" />
      <ElTableColumn prop="reflectivity" label="反射率" width="110" />
      <ElTableColumn prop="x" label="X" width="100" />
      <ElTableColumn prop="y" label="Y" width="100" />
      <ElTableColumn prop="z" label="Z" width="100" />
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
import { useRoute } from 'vue-router'
import { useICVApi } from '~/composables/useICVApi'

definePageMeta({
  layout: 'admin'
})

const api = useICVApi()
const route = useRoute()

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
</script>

<style scoped>
.card-title {
  font-weight: 700;
}

.pagination-wrap {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
