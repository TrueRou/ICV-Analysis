<template>
  <div class="admin-lidar">
    <el-card class="header-card">
      <div class="header-content">
        <h2 class="page-title">激光雷达管理</h2>
        <el-upload
          :auto-upload="false"
          :on-change="handleFileChange"
          :show-file-list="false"
          accept=".pcap"
        >
          <el-button type="primary" :loading="uploading">
            <span v-if="!uploading">导入 PCAP 文件</span>
            <span v-else>导入中...</span>
          </el-button>
        </el-upload>
      </div>
    </el-card>

    <el-tabs v-model="activeTab" class="content-tabs">
      <el-tab-pane label="扫描记录" name="scans">
        <el-card>
          <el-table :data="scans" v-loading="loadingScans" stripe>
            <el-table-column prop="scanId" label="扫描 ID" width="100" />
            <el-table-column prop="captureFile" label="文件名" min-width="200" />
            <el-table-column prop="totalPackets" label="数据包数" width="120" />
            <el-table-column prop="totalFrames" label="帧数" width="100" />
            <el-table-column prop="totalPoints" label="点数" width="120" />
            <el-table-column prop="startTime" label="开始时间" width="180" />
            <el-table-column prop="importTime" label="导入时间" width="180" />
            <el-table-column label="操作" width="120" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" @click="viewScanDetail(row.scanId)">
                  查看详情
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <el-pagination
            v-model:current-page="scanPage"
            v-model:page-size="scanPageSize"
            :total="scanTotal"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next, jumper"
            @current-change="loadScans"
            @size-change="loadScans"
            class="pagination"
          />
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="帧列表" name="frames">
        <el-card>
          <div class="filter-bar">
            <el-input
              v-model="frameFilter.scanId"
              placeholder="扫描 ID"
              style="width: 200px"
              clearable
            />
            <el-button type="primary" @click="loadFrames">查询</el-button>
          </div>

          <el-table :data="frames" v-loading="loadingFrames" stripe>
            <el-table-column prop="frameId" label="帧 ID" width="100" />
            <el-table-column prop="scanId" label="扫描 ID" width="100" />
            <el-table-column prop="frameIndex" label="帧索引" width="100" />
            <el-table-column prop="timestamp" label="时间戳" width="180" />
            <el-table-column prop="totalPoints" label="点数" width="120" />
          </el-table>

          <el-pagination
            v-model:current-page="framePage"
            v-model:page-size="framePageSize"
            :total="frameTotal"
            :page-sizes="[10, 20, 50, 100]"
            layout="total, sizes, prev, pager, next, jumper"
            @current-change="loadFrames"
            @size-change="loadFrames"
            class="pagination"
          />
        </el-card>
      </el-tab-pane>

      <el-tab-pane label="点云数据" name="points">
        <el-card>
          <div class="filter-bar">
            <el-input
              v-model="pointFilter.scanId"
              placeholder="扫描 ID"
              style="width: 150px"
              clearable
            />
            <el-input
              v-model="pointFilter.frameId"
              placeholder="帧 ID"
              style="width: 150px"
              clearable
            />
            <el-input
              v-model="pointFilter.channelIndex"
              placeholder="通道索引"
              style="width: 150px"
              clearable
            />
            <el-button type="primary" @click="loadPoints">查询</el-button>
          </div>

          <el-table :data="points" v-loading="loadingPoints" stripe>
            <el-table-column prop="pointId" label="点 ID" width="100" />
            <el-table-column prop="frameId" label="帧 ID" width="100" />
            <el-table-column prop="channelIndex" label="通道" width="80" />
            <el-table-column prop="distance" label="距离" width="100" />
            <el-table-column prop="reflectivity" label="反射率" width="100" />
            <el-table-column prop="azimuth" label="方位角" width="100" />
            <el-table-column prop="x" label="X" width="100" />
            <el-table-column prop="y" label="Y" width="100" />
            <el-table-column prop="z" label="Z" width="100" />
            <el-table-column prop="timestamp" label="时间戳" width="180" />
          </el-table>

          <el-pagination
            v-model:current-page="pointPage"
            v-model:page-size="pointPageSize"
            :total="pointTotal"
            :page-sizes="[20, 50, 100, 200]"
            layout="total, sizes, prev, pager, next, jumper"
            @current-change="loadPoints"
            @size-change="loadPoints"
            class="pagination"
          />
        </el-card>
      </el-tab-pane>
    </el-tabs>

    <el-drawer v-model="drawerVisible" title="扫描详情" size="50%">
      <div v-if="currentScan" class="scan-detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="扫描 ID">{{ currentScan.scanId }}</el-descriptions-item>
          <el-descriptions-item label="文件名">{{ currentScan.captureFile }}</el-descriptions-item>
          <el-descriptions-item label="数据包数">{{ currentScan.totalPackets }}</el-descriptions-item>
          <el-descriptions-item label="帧数">{{ currentScan.totalFrames }}</el-descriptions-item>
          <el-descriptions-item label="点数">{{ currentScan.totalPoints }}</el-descriptions-item>
          <el-descriptions-item label="开始时间">{{ currentScan.startTime }}</el-descriptions-item>
          <el-descriptions-item label="结束时间">{{ currentScan.endTime }}</el-descriptions-item>
          <el-descriptions-item label="导入时间">{{ currentScan.importTime }}</el-descriptions-item>
        </el-descriptions>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import type { UploadFile } from 'element-plus'
import type {
  LaserLidarScanResponse,
  LaserLidarFrameResponse,
  LaserLidarPointResponse,
} from '~/composables/useICVApi'

const api = useICVApi()

const activeTab = ref('scans')
const uploading = ref(false)

// 扫描记录
const scans = ref<LaserLidarScanResponse[]>([])
const loadingScans = ref(false)
const scanPage = ref(1)
const scanPageSize = ref(20)
const scanTotal = ref(0)

// 帧列表
const frames = ref<LaserLidarFrameResponse[]>([])
const loadingFrames = ref(false)
const framePage = ref(1)
const framePageSize = ref(20)
const frameTotal = ref(0)
const frameFilter = ref({ scanId: '' })

// 点云数据
const points = ref<LaserLidarPointResponse[]>([])
const loadingPoints = ref(false)
const pointPage = ref(1)
const pointPageSize = ref(100)
const pointTotal = ref(0)
const pointFilter = ref({ scanId: '', frameId: '', channelIndex: '' })

// 详情抽屉
const drawerVisible = ref(false)
const currentScan = ref<LaserLidarScanResponse | null>(null)

const handleFileChange = async (file: UploadFile) => {
  if (!file.raw) return

  uploading.value = true
  try {
    const result = await api.importLidarPcap(file.raw)
    ElMessage.success(`导入成功！扫描 ID: ${result.scanId}`)
    await loadScans()
  } catch (error: any) {
    ElMessage.error(error.message || '导入失败')
  } finally {
    uploading.value = false
  }
}

const loadScans = async () => {
  loadingScans.value = true
  try {
    const result = await api.listLidarScans({
      page: scanPage.value,
      pageSize: scanPageSize.value,
    })
    scans.value = result.items
    scanTotal.value = result.total
  } catch (error: any) {
    ElMessage.error(error.message || '加载失败')
  } finally {
    loadingScans.value = false
  }
}

const loadFrames = async () => {
  if (!frameFilter.value.scanId) {
    ElMessage.warning('请输入扫描 ID')
    return
  }

  loadingFrames.value = true
  try {
    const result = await api.listLidarFrames({
      scanId: Number(frameFilter.value.scanId),
      page: framePage.value,
      pageSize: framePageSize.value,
    })
    frames.value = result.items
    frameTotal.value = result.total
  } catch (error: any) {
    ElMessage.error(error.message || '加载失败')
  } finally {
    loadingFrames.value = false
  }
}

const loadPoints = async () => {
  if (!pointFilter.value.scanId && !pointFilter.value.frameId) {
    ElMessage.warning('请至少输入扫描 ID 或帧 ID')
    return
  }

  loadingPoints.value = true
  try {
    const result = await api.listLidarPoints({
      scanId: pointFilter.value.scanId ? Number(pointFilter.value.scanId) : undefined,
      frameId: pointFilter.value.frameId ? Number(pointFilter.value.frameId) : undefined,
      channelIndex: pointFilter.value.channelIndex ? Number(pointFilter.value.channelIndex) : undefined,
      page: pointPage.value,
      pageSize: pointPageSize.value,
    })
    points.value = result.items
    pointTotal.value = result.total
  } catch (error: any) {
    ElMessage.error(error.message || '加载失败')
  } finally {
    loadingPoints.value = false
  }
}

const viewScanDetail = async (scanId: number) => {
  try {
    currentScan.value = await api.getLidarScan(scanId)
    drawerVisible.value = true
  } catch (error: any) {
    ElMessage.error(error.message || '加载详情失败')
  }
}

onMounted(() => {
  loadScans()
})
</script>

<style scoped>
.admin-lidar {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.header-card {
  margin-bottom: 0;
}

.header-content {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.page-title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
  color: #303133;
}

.content-tabs {
  flex: 1;
}

.filter-bar {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
}

.pagination {
  margin-top: 16px;
  justify-content: flex-end;
}

.scan-detail {
  padding: 16px;
}
</style>
