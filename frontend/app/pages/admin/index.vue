<template>
  <div>
    <ElRow :gutter="16">
      <ElCol :span="8">
        <ElCard shadow="hover">
          <ElStatistic title="扫描记录总数" :value="stats.scanTotal" />
        </ElCard>
      </ElCol>
      <ElCol :span="8">
        <ElCard shadow="hover">
          <ElStatistic title="GNSS 数据量" :value="stats.gnssTotal" />
        </ElCard>
      </ElCol>
      <ElCol :span="8">
        <ElCard shadow="hover">
          <ElStatistic title="最近点数量" :value="stats.recentPoints" />
        </ElCard>
      </ElCol>
    </ElRow>

    <ElCard class="mt16" shadow="never">
      <template #header>
        <div class="card-title">快速操作</div>
      </template>
      <ElSpace wrap>
        <ElButton v-if="can('laser:import')" type="primary" @click="router.push('/admin/lidar/import')">激光雷达数据导入</ElButton>
        <ElButton @click="router.push('/admin/lidar/list')">激光雷达数据列表</ElButton>
        <ElButton v-if="can('gnss:import')" @click="router.push('/admin/gnss/import')">GNSS 数据导入</ElButton>
        <ElButton @click="router.push('/admin/gnss/list')">GNSS 数据列表</ElButton>
        <ElButton v-if="can('mmwave:import')" @click="router.push('/admin/mmwave/import')">毫米波数据导入</ElButton>
        <ElButton @click="router.push('/admin/mmwave/list')">毫米波数据列表</ElButton>
        <ElButton v-if="can('export:create')" @click="router.push('/admin/export')">数据导出</ElButton>
        <ElButton :loading="loading" @click="loadDashboard">刷新统计</ElButton>
      </ElSpace>
    </ElCard>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { useICVApi } from '~/composables/useICVApi'

definePageMeta({
  layout: 'admin'
})

const router = useRouter()
const api = useICVApi()
const auth = useAuth()

const can = (permissionCode: string) => {
  if (!auth.access.value)
    return true
  return auth.hasPermission(permissionCode)
}

const loading = ref(false)
const stats = reactive({
  scanTotal: 0,
  gnssTotal: 0,
  recentPoints: 0
})

const loadDashboard = async () => {
  loading.value = true
  try {
    const [scans, gnss] = await Promise.all([
      api.listLidarScans({ page: 1, pageSize: 1 }),
      api.listAllGnssData()
    ])

    stats.scanTotal = scans.total || 0
    stats.gnssTotal = gnss.length || 0

    const firstScan = scans.items?.[0]
    if (firstScan?.id) {
      const points = await api.listLidarPoints({ scanId: firstScan.id, page: 1, pageSize: 1 })
      stats.recentPoints = points.total || 0
    }
  }
  catch (error: any) {
    ElMessage.error(error?.message || '仪表盘加载失败')
  }
  finally {
    loading.value = false
  }
}

onMounted(() => {
  loadDashboard()
})
</script>

<style scoped>
.card-title {
  font-weight: 700;
}

.mt16 {
  margin-top: 16px;
}
</style>
