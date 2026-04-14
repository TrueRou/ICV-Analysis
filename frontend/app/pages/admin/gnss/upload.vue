<template>
  <ElCard shadow="never">
    <template #header><div class="card-title">GNSS 上传</div></template>

    <ElUpload :auto-upload="false" :limit="1" @change="handleFileChange">
      <template #trigger>
        <ElButton>选择 GNSS 文件</ElButton>
      </template>
    </ElUpload>

    <div class="mt16">
      <ElButton type="primary" :loading="loading" @click="submitUpload">上传</ElButton>
    </div>
  </ElCard>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { ref } from 'vue'
import { useICVApi } from '~/composables/useICVApi'

const api = useICVApi()
const loading = ref(false)
const file = ref<File | null>(null)

const handleFileChange = (uploadFile: any) => {
  file.value = uploadFile?.raw || null
}

const submitUpload = async () => {
  if (!file.value) {
    ElMessage.warning('请先选择 GNSS 文件')
    return
  }

  const formData = new FormData()
  formData.append('file', file.value)

  loading.value = true
  try {
    await api.uploadGnssFile(file.value)
    ElMessage.success('上传成功')
  }
  catch (error: any) {
    ElMessage.error(error?.message || 'GNSS 上传失败，可能后端接口未开放')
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

.mt16 {
  margin-top: 16px;
}
</style>
