<template>
  <ElCard shadow="never">
    <template #header><div class="card-title">扫描详情</div></template>

    <ElForm inline>
      <ElFormItem label="ScanID">
        <ElInputNumber v-model="scanId" :min="1" :controls="false" />
      </ElFormItem>
      <ElFormItem>
        <ElButton type="primary" :loading="loading" @click="loadDetail">查询详情</ElButton>
      </ElFormItem>
    </ElForm>

    <ElDescriptions :column="2" border>
      <ElDescriptionsItem label="Scan ID">{{ detail?.scanId || '-' }}</ElDescriptionsItem>
      <ElDescriptionsItem label="Capture File">{{ detail?.captureFile || '-' }}</ElDescriptionsItem>
      <ElDescriptionsItem label="Total Packets">{{ detail?.totalPackets || '-' }}</ElDescriptionsItem>
      <ElDescriptionsItem label="Total Frames">{{ detail?.totalFrames || '-' }}</ElDescriptionsItem>
      <ElDescriptionsItem label="Total Points">{{ detail?.totalPoints || '-' }}</ElDescriptionsItem>
      <ElDescriptionsItem label="Import Time">{{ detail?.importTime || '-' }}</ElDescriptionsItem>
      <ElDescriptionsItem label="Start Time">{{ detail?.startTime || '-' }}</ElDescriptionsItem>
      <ElDescriptionsItem label="End Time">{{ detail?.endTime || '-' }}</ElDescriptionsItem>
    </ElDescriptions>
  </ElCard>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { ref } from 'vue'
import { useRoute } from 'vue-router'
import { useICVApi } from '~/composables/useICVApi'

const api = useICVApi()
const route = useRoute()

const loading = ref(false)
const scanId = ref<number | undefined>(
  Number(route.query.scanId) || undefined
)
const detail = ref<any>(null)

const loadDetail = async () => {
  if (!scanId.value) {
    ElMessage.warning('请填写 ScanID')
    return
  }

  loading.value = true
  try {
    detail.value = await api.getLidarScan(scanId.value)
  }
  catch (error: any) {
    ElMessage.error(error?.message || '扫描详情加载失败')
  }
  finally {
    loading.value = false
  }
}

if (scanId.value)
  loadDetail()
</script>

<style scoped>
.card-title {
  font-weight: 700;
}
</style>
