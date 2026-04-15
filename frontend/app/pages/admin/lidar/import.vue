<template>
  <ElRow :gutter="16">
    <ElCol :xs="24" :md="12">
      <ElCard shadow="never" class="mb16">
        <template #header><div class="card-title">激光雷达数据导入</div></template>

        <ElForm label-width="110px">
          <ElFormItem label="最大包数">
            <ElInputNumber v-model="form.maxPackets" :min="0" />
          </ElFormItem>
          <ElFormItem label="文件">
            <ElUpload :auto-upload="false" :limit="1" @change="handleFileChange">
              <template #trigger>
                <ElButton>选择文件</ElButton>
              </template>
            </ElUpload>
          </ElFormItem>
          <ElFormItem>
            <ElSpace>
              <ElButton type="primary" :loading="loading" @click="submitImport">开始导入</ElButton>
            </ElSpace>
          </ElFormItem>
        </ElForm>
      </ElCard>
    </ElCol>

    <ElCol :xs="24" :md="12">
      <ElCard shadow="never" class="mb16">
        <template #header><div class="card-title">导入结果</div></template>
        <ElDescriptions :column="1" border>
          <ElDescriptionsItem label="Scan ID">{{ result?.scanId || '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="Capture File">{{ result?.captureFile || '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="Imported Packets">{{ result?.importedPackets || '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="Imported Frames">{{ result?.importedFrames || '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="Imported Points">{{ result?.importedPoints || '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="Motor RPM">{{ result?.motorRpm || '-' }}</ElDescriptionsItem>
          <ElDescriptionsItem label="Echo Mode">{{ result?.echoMode || '-' }}</ElDescriptionsItem>
        </ElDescriptions>
      </ElCard>
    </ElCol>
  </ElRow>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useICVApi, type LaserLidarImportResponse } from '~/composables/useICVApi'

definePageMeta({
  layout: 'admin'
})

const api = useICVApi()
const router = useRouter()

const loading = ref(false)
const file = ref<File | null>(null)
const result = ref<LaserLidarImportResponse | null>(null)

const form = reactive({
  maxPackets: 0
})

const handleFileChange = (uploadFile: any) => {
  file.value = uploadFile?.raw || null
}

const submitImport = async () => {
  if (!file.value) {
    ElMessage.warning('请先选择文件')
    return
  }

  loading.value = true
  try {
    result.value = await api.importLidarPcap(
      file.value,
      form.maxPackets > 0 ? form.maxPackets : undefined
    )
    ElMessage.success('数据导入成功')
  }
  catch (error: any) {
    ElMessage.error(error?.message || '激光雷达数据导入失败')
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
</style>
