<template>
  <ElCard shadow="never">
    <template #header><div class="card-title">激光雷达帧数据</div></template>

    <ElForm inline>
      <ElFormItem label="ScanID">
        <ElInputNumber v-model="query.scanId" :min="1" :controls="false" />
      </ElFormItem>
      <ElFormItem label="起始帧">
        <ElInputNumber v-model="query.frameIndexStart" :min="0" :controls="false" />
      </ElFormItem>
      <ElFormItem label="结束帧">
        <ElInputNumber v-model="query.frameIndexEnd" :min="0" :controls="false" />
      </ElFormItem>
      <ElFormItem>
        <ElButton type="primary" @click="loadData">查询</ElButton>
      </ElFormItem>
    </ElForm>

    <ElTable v-loading="loading" :data="records" style="width: 100%">
      <ElTableColumn prop="timestamp" label="时间" min-width="180" />
      <ElTableColumn prop="frameId" label="FrameID" width="120" />
      <ElTableColumn prop="frameIndex" label="帧索引" width="120" />
      <ElTableColumn prop="totalPoints" label="点数" width="120" />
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
  frameIndexStart: undefined,
  frameIndexEnd: undefined,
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
    const data = await api.listLidarFrames({
      scanId: Number(query.scanId),
      frameIndexStart: query.frameIndexStart ?? undefined,
      frameIndexEnd: query.frameIndexEnd ?? undefined,
      page: query.page,
      pageSize: query.pageSize
    })
    records.value = data.items || []
    total.value = data.total || 0
  }
  catch (error: any) {
    ElMessage.error(error?.message || '帧数据加载失败')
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
