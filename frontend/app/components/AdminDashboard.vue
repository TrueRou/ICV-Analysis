<template>
  <div class="admin-dashboard">
    <div class="stats-grid">
      <el-card class="stat-card">
        <div class="stat-content">
          <div class="stat-icon lidar-icon">📡</div>
          <div class="stat-info">
            <div class="stat-label">激光雷达扫描</div>
            <div class="stat-value">{{ lidarStats.totalScans }}</div>
            <div class="stat-meta">{{ lidarStats.totalPoints }} 个点</div>
          </div>
        </div>
      </el-card>

      <el-card class="stat-card">
        <div class="stat-content">
          <div class="stat-icon gnss-icon">🛰️</div>
          <div class="stat-info">
            <div class="stat-label">GNSS 数据</div>
            <div class="stat-value">{{ gnssStats.totalRecords }}</div>
            <div class="stat-meta">{{ gnssStats.avgSatellites }} 平均卫星数</div>
          </div>
        </div>
      </el-card>

      <el-card class="stat-card">
        <div class="stat-content">
          <div class="stat-icon frame-icon">🎞️</div>
          <div class="stat-info">
            <div class="stat-label">雷达帧数</div>
            <div class="stat-value">{{ lidarStats.totalFrames }}</div>
            <div class="stat-meta">来自 {{ lidarStats.totalScans }} 次扫描</div>
          </div>
        </div>
      </el-card>

      <el-card class="stat-card">
        <div class="stat-content">
          <div class="stat-icon status-icon">✅</div>
          <div class="stat-info">
            <div class="stat-label">系统状态</div>
            <div class="stat-value">正常</div>
            <div class="stat-meta">所有服务运行中</div>
          </div>
        </div>
      </el-card>
    </div>

    <div class="content-grid">
      <el-card class="recent-card">
        <template #header>
          <div class="card-header">
            <span class="card-title">最近激光雷达扫描</span>
            <el-button link type="primary" @click="$emit('navigate', 'lidar')">
              查看全部 →
            </el-button>
          </div>
        </template>
        <el-table :data="recentScans" v-loading="loadingScans" stripe>
          <el-table-column prop="scanId" label="扫描 ID" width="100" />
          <el-table-column prop="captureFile" label="文件名" min-width="180" show-overflow-tooltip />
          <el-table-column prop="totalFrames" label="帧数" width="100" />
          <el-table-column prop="totalPoints" label="点数" width="120" />
          <el-table-column prop="importTime" label="导入时间" width="180" />
        </el-table>
      </el-card>

      <el-card class="recent-card">
        <template #header>
          <div class="card-header">
            <span class="card-title">最近 GNSS 数据</span>
            <el-button link type="primary" @click="$emit('navigate', 'gnss')">
              查看全部 →
            </el-button>
          </div>
        </template>
        <el-table :data="recentGnss" v-loading="loadingGnss" stripe>
          <el-table-column prop="id" label="ID" width="80" />
          <el-table-column prop="latitude" label="纬度" width="120" />
          <el-table-column prop="longitude" label="经度" width="120" />
          <el-table-column prop="altitude" label="海拔" width="100" />
          <el-table-column prop="nsvNum" label="卫星数" width="100" />
          <el-table-column prop="status" label="状态" width="100" />
        </el-table>
      </el-card>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import type { LaserLidarScanResponse, GnssData } from '~/composables/useICVApi'

defineEmits<{
  navigate: [menu: string]
}>()

const api = useICVApi()

const loadingScans = ref(false)
const loadingGnss = ref(false)

const recentScans = ref<LaserLidarScanResponse[]>([])
const recentGnss = ref<GnssData[]>([])

const lidarStats = computed(() => {
  const totalScans = recentScans.value.length
  const totalFrames = recentScans.value.reduce((sum, scan) => sum + (scan.totalFrames || 0), 0)
  const totalPoints = recentScans.value.reduce((sum, scan) => sum + (scan.totalPoints || 0), 0)

  return {
    totalScans,
    totalFrames,
    totalPoints: totalPoints.toLocaleString(),
  }
})

const gnssStats = computed(() => {
  const totalRecords = recentGnss.value.length
  const avgSatellites = totalRecords > 0
    ? Math.round(recentGnss.value.reduce((sum, data) => sum + (data.nsvNum || 0), 0) / totalRecords)
    : 0

  return {
    totalRecords,
    avgSatellites,
  }
})

const loadRecentScans = async () => {
  loadingScans.value = true
  try {
    const result = await api.listLidarScans({ page: 1, pageSize: 5 })
    recentScans.value = result.items
  } catch (error: any) {
    ElMessage.error(error.message || '加载激光雷达数据失败')
  } finally {
    loadingScans.value = false
  }
}

const loadRecentGnss = async () => {
  loadingGnss.value = true
  try {
    const allData = await api.listAllGnssData()
    recentGnss.value = allData.slice(0, 5)
  } catch (error: any) {
    ElMessage.error(error.message || '加载 GNSS 数据失败')
  } finally {
    loadingGnss.value = false
  }
}

onMounted(() => {
  loadRecentScans()
  loadRecentGnss()
})
</script>

<style scoped>
.admin-dashboard {
  display: flex;
  flex-direction: column;
  gap: 24px;
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
  gap: 16px;
}

.stat-card {
  border-radius: 8px;
  transition: transform 0.2s, box-shadow 0.2s;
}

.stat-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.1);
}

.stat-content {
  display: flex;
  align-items: center;
  gap: 16px;
}

.stat-icon {
  font-size: 48px;
  width: 64px;
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
}

.lidar-icon {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
}

.gnss-icon {
  background: linear-gradient(135deg, #f093fb 0%, #f5576c 100%);
}

.frame-icon {
  background: linear-gradient(135deg, #4facfe 0%, #00f2fe 100%);
}

.status-icon {
  background: linear-gradient(135deg, #43e97b 0%, #38f9d7 100%);
}

.stat-info {
  flex: 1;
}

.stat-label {
  font-size: 14px;
  color: #909399;
  margin-bottom: 4px;
}

.stat-value {
  font-size: 28px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 4px;
}

.stat-meta {
  font-size: 12px;
  color: #c0c4cc;
}

.content-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(500px, 1fr));
  gap: 16px;
}

.recent-card {
  border-radius: 8px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.card-title {
  font-size: 16px;
  font-weight: 600;
  color: #303133;
}

@media (max-width: 1200px) {
  .content-grid {
    grid-template-columns: 1fr;
  }
}
</style>
