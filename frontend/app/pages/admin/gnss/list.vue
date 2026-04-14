<template>
    <ElCard shadow="never" class="mb16">
      <template #header><div class="card-title">GNSS 上传</div></template>

      <ElUpload :auto-upload="false" :limit="1" @change="handleFileChange">
        <template #trigger>
          <ElButton>选择 GNSS 文件</ElButton>
        </template>
      </ElUpload>

      <div class="mt16">
        <ElButton type="primary" :loading="uploadLoading" @click="submitUpload">上传</ElButton>
      </div>
    </ElCard>

  <ElCard shadow="never">
    <template #header><div class="card-title">GNSS 时间范围查询</div></template>

    <ElForm inline>
      <ElFormItem label="开始时间">
        <ElDatePicker v-model="query.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="开始时间" />
      </ElFormItem>
      <ElFormItem label="结束时间">
        <ElDatePicker v-model="query.endTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="结束时间" />
      </ElFormItem>
      <ElFormItem>
        <ElButton type="primary" :loading="loading" @click="loadRange">查询</ElButton>
      </ElFormItem>
    </ElForm>

    <ElTable :data="records" style="width: 100%">
      <ElTableColumn prop="id" label="ID" min-width="180" />
      <ElTableColumn prop="time" label="时间" min-width="180" />
      <ElTableColumn prop="lat" label="纬度" width="120" />
      <ElTableColumn prop="lng" label="经度" width="120" />
      <ElTableColumn prop="alt" label="高度" width="120" />
    </ElTable>

    <div class="pagination-wrap">
      <ElPagination
        v-model:current-page="query.page"
        v-model:page-size="query.pageSize"
        :total="query.total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next"
        @change="loadRange"
      />
    </div>
  </ElCard>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { reactive, ref } from 'vue'
import { useICVApi } from '~/composables/useICVApi'

definePageMeta({
  layout: 'admin'
})

const api = useICVApi()
const loading = ref(false)
const records = ref<any[]>([])
const allRecords = ref<any[]>([])
const query = reactive({
  startTime: '',
  endTime: '',
  page: 1,
  pageSize: 20,
  total: 0
})

// Upload section
const uploadLoading = ref(false)
const file = ref<File | null>(null)

const handleFileChange = (uploadFile: any) => {
  file.value = uploadFile?.raw || null
}

const submitUpload = async () => {
  if (!file.value) {
    ElMessage.warning('请先选择 GNSS 文件')
    return
  }

  uploadLoading.value = true
  try {
    await api.uploadGnssFile(file.value)
    ElMessage.success('上传成功')
    await loadRange()
  }
  catch (error: any) {
    ElMessage.error(error?.message || 'GNSS 上传失败，可能后端接口未开放')
  }
  finally {
    uploadLoading.value = false
  }
}

const loadRange = async () => {
  if (!query.startTime || !query.endTime) {
    ElMessage.warning('请填写开始和结束时间')
    return
  }

  loading.value = true
  try {
    allRecords.value = await api.listGnssDataByTimeRange(query.startTime, query.endTime)
    query.total = allRecords.value.length
    const start = (query.page - 1) * query.pageSize
    records.value = allRecords.value.slice(start, start + query.pageSize)
  }
  catch (error: any) {
    records.value = []
    query.total = 0
    ElMessage.error(error?.message || 'GNSS 范围查询失败')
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
