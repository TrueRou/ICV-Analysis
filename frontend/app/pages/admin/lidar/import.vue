<template>
  <ElRow :gutter="16">
    <ElCol :span="12">
      <ElCard shadow="never">
        <template #header><div class="card-title">导入雷达文件</div></template>
        <ElForm label-width="110px">
          <ElFormItem label="最大包数">
            <ElInputNumber v-model="importForm.maxPackets" :min="0" />
          </ElFormItem>
          <ElFormItem label="文件">
            <ElUpload :auto-upload="false" :limit="1" @change="handleRadarFileChange">
              <template #trigger>
                <ElButton>选择文件</ElButton>
              </template>
            </ElUpload>
          </ElFormItem>
          <ElFormItem>
            <ElButton type="primary" :loading="loading" @click="submitImport">开始导入</ElButton>
          </ElFormItem>
        </ElForm>
      </ElCard>
    </ElCol>

    <ElCol :span="12">
      <ElCard shadow="never">
        <template #header><div class="card-title">导入结果</div></template>
        <ElDescriptions :column="1" border>
          <ElDescriptionsItem label="Scan ID">{{ importResult?.scanId || '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="Capture File">{{ importResult?.captureFile || '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="Total Packets">{{ importResult?.totalPackets || '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="Total Frames">{{ importResult?.totalFrames || '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="Total Points">{{ importResult?.totalPoints || '-' }}</ElDescriptionsItem>
        </ElDescriptions>
      </ElCard>
    </ElCol>
  </ElRow>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { reactive, ref } from 'vue'
import { useICVApi } from '~/composables/useICVApi'

const api = useICVApi()

const importForm = reactive({
  maxPackets: 0
})

const loading = ref(false)
const radarImportFile = ref<File | null>(null)
const importResult = ref<any>(null)

const handleRadarFileChange = (uploadFile: any) => {
  radarImportFile.value = uploadFile?.raw || null
}

const submitImport = async () => {
  if (!radarImportFile.value) {
    ElMessage.warning('请先选择文件')
    return
  }

  loading.value = true
  try {
    importResult.value = await api.importLidarPcap(
      radarImportFile.value,
      importForm.maxPackets > 0 ? importForm.maxPackets : undefined
    )
    ElMessage.success('导入成功')
  }
  catch (error: any) {
    ElMessage.error(error?.message || '导入失败')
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
</style>
