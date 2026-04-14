<template>
  <ElContainer class="admin-layout">
    <ElAside width="240px" class="admin-aside">
      <div class="logo">ICV Admin</div>
      <ElMenu
        :default-active="route.path"
        :default-openeds="['lidar', 'gnss']"
        class="menu"
        @select="handleSelect"
      >
        <ElMenuItem index="/admin">仪表盘</ElMenuItem>

        <ElSubMenu index="lidar">
          <template #title>激光雷达</template>
          <ElMenuItem index="/admin/lidar/sessions">扫描记录</ElMenuItem>
          <ElMenuItem index="/admin/lidar/import">导入 PCAP</ElMenuItem>
          <ElMenuItem index="/admin/lidar/objects">帧数据</ElMenuItem>
          <ElMenuItem index="/admin/lidar/clusters">点数据</ElMenuItem>
          <ElMenuItem index="/admin/lidar/realtime">扫描详情</ElMenuItem>
        </ElSubMenu>

        <ElSubMenu index="gnss">
          <template #title>GNSS</template>
          <ElMenuItem index="/admin/gnss">接口概览</ElMenuItem>
          <ElMenuItem index="/admin/gnss/upload">数据上传</ElMenuItem>
          <ElMenuItem index="/admin/gnss/list">数据列表</ElMenuItem>
          <ElMenuItem index="/admin/gnss/range">时间范围查询</ElMenuItem>
        </ElSubMenu>
      </ElMenu>
    </ElAside>

    <ElContainer>
      <ElHeader class="admin-header">
        <div class="title">管理面板</div>
        <NuxtLink to="/">
          <ElButton plain>返回首页</ElButton>
        </NuxtLink>
      </ElHeader>
      <ElMain class="admin-main">
        <NuxtPage v-if="route.path !== '/admin'" />
        <div v-else>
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
              <ElButton type="primary" @click="router.push('/admin/lidar/sessions')">扫描记录</ElButton>
              <ElButton @click="router.push('/admin/lidar/import')">导入 PCAP</ElButton>
              <ElButton @click="router.push('/admin/gnss/list')">GNSS 列表</ElButton>
              <ElButton :loading="loading" @click="loadDashboard">刷新统计</ElButton>
            </ElSpace>
          </ElCard>
        </div>
      </ElMain>
    </ElContainer>
  </ElContainer>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { useICVApi } from '~/composables/useICVApi'

const route = useRoute()
const router = useRouter()
const api = useICVApi()

const loading = ref(false)
const stats = reactive({
  scanTotal: 0,
  gnssTotal: 0,
  recentPoints: 0
})

const handleSelect = (index: string) => {
  router.push(index)
}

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
    if (firstScan?.scanId) {
      const points = await api.listLidarPoints({ scanId: firstScan.scanId, page: 1, pageSize: 1 })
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
  if (route.path === '/admin') {
    loadDashboard()
  }
})
</script>

<style scoped>
.admin-layout {
  min-height: 100vh;
  background: #f5f7fa;
}

.admin-aside {
  border-right: 1px solid #ebeef5;
  background: #fff;
}

.logo {
  height: 56px;
  line-height: 56px;
  text-align: center;
  font-size: 18px;
  font-weight: 700;
  border-bottom: 1px solid #ebeef5;
}

.menu {
  border-right: none;
}

.admin-header {
  border-bottom: 1px solid #ebeef5;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.admin-main {
  padding: 16px;
}

.title {
  font-size: 18px;
  font-weight: 700;
}
</style>
