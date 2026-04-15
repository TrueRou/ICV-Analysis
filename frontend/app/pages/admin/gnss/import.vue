<template>
  <ElRow :gutter="16">
    <ElCol :xs="24" :md="12">
      <ElCard shadow="never" class="mb16">
        <template #header><div class="card-title">GNSS 数据导入</div></template>

        <ElSpace class="mt16">
          <ElButton type="primary" :loading="loading" @click="submitUpload">开始导入</ElButton>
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

      <ElCard shadow="never" class="mb16">
        <template #header>
          <div class="card-header">
            <div class="card-title">实时推送（示例）</div>
            <ElSpace>
              <ElTag :type="statusTagType" effect="light">{{ statusText }}</ElTag>
              <ElButton
                size="small"
                :type="isConnected ? 'danger' : 'primary'"
                @click="toggleWsConnection"
              >
                {{ isConnected ? '断开连接' : '连接推送' }}
              </ElButton>
            </ElSpace>
          </div>
        </template>

        <ElAlert
          v-if="wsErrorMessage"
          :title="wsErrorMessage"
          type="warning"
          show-icon
          :closable="false"
          class="mb12"
        />

        <ElTable :data="wsMessages" size="small" empty-text="暂无推送数据">
          <ElTableColumn prop="sequence" label="#" width="70" />
          <ElTableColumn prop="timestamp" label="时间" min-width="170" />
          <ElTableColumn label="纬度" min-width="120">
            <template #default="scope">
              {{ formatCoordinate(scope.row.latitude) }}
            </template>
          </ElTableColumn>
          <ElTableColumn label="经度" min-width="120">
            <template #default="scope">
              {{ formatCoordinate(scope.row.longitude) }}
            </template>
          </ElTableColumn>
          <ElTableColumn label="速度(m/s)" min-width="110">
            <template #default="scope">
              {{ formatSpeed(scope.row.speedMps) }}
            </template>
          </ElTableColumn>
        </ElTable>
      </ElCard>
    </ElCol>
  </ElRow>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useICVApi, type GnssParseResult } from '~/composables/useICVApi'
import { useGnssDemoWs } from '~/composables/useGnssDemoWs'

definePageMeta({
  layout: 'admin'
})

const api = useICVApi()
const router = useRouter()

const loading = ref(false)
const file = ref<File | null>(null)
const result = ref<GnssParseResult | null>(null)

const {
  status: wsStatus,
  messages: wsMessages,
  errorMessage: wsErrorMessage,
  connect,
  disconnect,
} = useGnssDemoWs()

const isConnected = computed(() => wsStatus.value === 'connected')

const statusText = computed(() => {
  switch (wsStatus.value) {
    case 'connecting':
      return '连接中'
    case 'connected':
      return '已连接'
    case 'error':
      return '异常'
    default:
      return '未连接'
  }
})

const statusTagType = computed(() => {
  switch (wsStatus.value) {
    case 'connected':
      return 'success'
    case 'connecting':
      return 'warning'
    case 'error':
      return 'danger'
    default:
      return 'info'
  }
})

const formatCoordinate = (value: number) => value.toFixed(6)

const formatSpeed = (value: number) => value.toFixed(2)

const toggleWsConnection = () => {
  if (isConnected.value) {
    disconnect()
    return
  }

  connect()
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

onMounted(() => {
  connect()
})

onBeforeUnmount(() => {
  disconnect()
})
</script>

<style scoped>
.card-title {
  font-weight: 700;
}

.mb16 {
  margin-bottom: 16px;
}

.mb12 {
  margin-bottom: 12px;
}
</style>
