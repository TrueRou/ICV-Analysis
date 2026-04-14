<template>
  <ElRow :gutter="16">
    <ElCol :xs="24" :md="12">
      <ElCard shadow="never" class="mb16">
        <template #header><div class="card-title">GNSS 数据导入</div></template>

        <ElUpload :auto-upload="false" :limit="1" @change="handleFileChange">
          <template #trigger>
            <ElButton>选择 GNSS 文件</ElButton>
          </template>
        </ElUpload>

        <ElSpace class="mt16">
          <ElButton type="primary" :loading="loading" @click="submitUpload">开始导入</ElButton>
          <ElButton @click="router.push('/admin/gnss/list')">查看数据列表</ElButton>
        </ElSpace>
      </ElCard>
    </ElCol>

    <ElCol :xs="24" :md="12">
      <ElCard shadow="never" class="mb16">
        <template #header><div class="card-title">导入结果</div></template>
        <ElDescriptions :column="1" border>
          <ElDescriptionsItem label="文件名">{{ result?.filename || '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="总行数">{{ result?.totalLines ?? '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="解析成功">{{ result?.successCount ?? '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="解析失败">{{ result?.failedCount ?? '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="重复记录">{{ result?.duplicateCount ?? '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="成功保存">{{ result?.savedCount ?? '-' }}</ElDescriptionsItem>
        </ElDescriptions>
      </ElCard>
    </ElCol>
  </ElRow>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useICVApi, type GnssParseResult } from '~/composables/useICVApi'

definePageMeta({
  layout: 'admin'
})

const api = useICVApi()
const router = useRouter()

const loading = ref(false)
const file = ref<File | null>(null)
const result = ref<GnssParseResult | null>(null)

const handleFileChange = (uploadFile: any) => {
  file.value = uploadFile?.raw || null
}

const submitUpload = async () => {
  if (!file.value) {
    ElMessage.warning('请先选择 GNSS 文件')
    return
  }

  loading.value = true
  try {
    result.value = await api.uploadGnssFile(file.value)
    ElMessage.success('数据导入成功')
  }
  catch (error: any) {
    ElMessage.error(error?.message || 'GNSS 数据导入失败')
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

.mb16 {
  margin-bottom: 16px;
}

.mt16 {
  margin-top: 16px;
}
</style>
