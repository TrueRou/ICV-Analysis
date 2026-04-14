<template>
  <ElCard shadow="never">
    <template #header><div class="card-title">GNSS 数据列表</div></template>

    <ElSpace>
      <ElButton type="primary" :loading="loading" @click="loadList">刷新</ElButton>
      <ElButton type="danger" plain @click="clearAll">清空数据</ElButton>
    </ElSpace>

    <ElTable class="mt16" :data="records" style="width: 100%">
      <ElTableColumn prop="id" label="ID" min-width="180" />
      <ElTableColumn prop="time" label="时间" min-width="180" />
      <ElTableColumn prop="lat" label="纬度" width="120" />
      <ElTableColumn prop="lng" label="经度" width="120" />
      <ElTableColumn prop="alt" label="高度" width="120" />
    </ElTable>

    <div class="pagination-wrap">
      <ElPagination
        v-model:current-page="pager.page"
        v-model:page-size="pager.pageSize"
        :total="pager.total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next"
        @change="loadList"
      />
    </div>
  </ElCard>
</template>

<script setup lang="ts">
import { ElMessage, ElMessageBox } from 'element-plus'
import { onMounted, reactive, ref } from 'vue'
import { useICVApi } from '~/composables/useICVApi'

const api = useICVApi()
const loading = ref(false)
const records = ref<any[]>([])
const allRecords = ref<any[]>([])
const pager = reactive({ page: 1, pageSize: 20, total: 0 })

const loadList = async () => {
  loading.value = true
  try {
    allRecords.value = await api.listAllGnssData()
    pager.total = allRecords.value.length
    const start = (pager.page - 1) * pager.pageSize
    records.value = allRecords.value.slice(start, start + pager.pageSize)
  }
  catch (error: any) {
    records.value = []
    pager.total = 0
    ElMessage.error(error?.message || 'GNSS 列表加载失败')
  }
  finally {
    loading.value = false
  }
}

const clearAll = async () => {
  try {
    await ElMessageBox.confirm('确认清空 GNSS 数据吗？', '警告', { type: 'warning' })
    await api.deleteAllGnssData()
    ElMessage.success('已清空 GNSS 数据')
    await loadList()
  }
  catch {
    // ignore cancel
  }
}

onMounted(loadList)
</script>

<style scoped>
.card-title {
  font-weight: 700;
}

.mt16 {
  margin-top: 16px;
}

.pagination-wrap {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
