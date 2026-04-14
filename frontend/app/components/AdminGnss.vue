<template>
  <div class="admin-gnss">
    <el-card class="header-card">
      <div class="header-content">
        <h2 class="page-title">GNSS 数据管理</h2>
        <div class="header-actions">
          <el-upload
            :auto-upload="false"
            :on-change="handleFileChange"
            :show-file-list="false"
            accept=".txt,.csv"
          >
            <el-button type="primary" :loading="uploading">
              <span v-if="!uploading">上传 GNSS 文件</span>
              <span v-else>上传中...</span>
            </el-button>
          </el-upload>
          <el-button type="danger" @click="handleDeleteAll" :loading="deleting">
            清空所有数据
          </el-button>
        </div>
      </div>
    </el-card>

    <el-card v-if="parseResult" class="result-card">
      <h3 class="result-title">上传结果</h3>
      <el-descriptions :column="3" border>
        <el-descriptions-item label="文件名">{{ parseResult.filename }}</el-descriptions-item>
        <el-descriptions-item label="总行数">{{ parseResult.totalLines }}</el-descriptions-item>
        <el-descriptions-item label="成功解析">{{ parseResult.successCount }}</el-descriptions-item>
        <el-descriptions-item label="解析失败">{{ parseResult.failedCount }}</el-descriptions-item>
        <el-descriptions-item label="重复数据">{{ parseResult.duplicateCount }}</el-descriptions-item>
        <el-descriptions-item label="保存数量">{{ parseResult.savedCount }}</el-descriptions-item>
      </el-descriptions>
    </el-card>

    <el-card>
      <div class="filter-bar">
        <el-date-picker
          v-model="timeRange"
          type="datetimerange"
          range-separator="至"
          start-placeholder="开始时间"
          end-placeholder="结束时间"
          format="YYYY-MM-DD HH:mm:ss"
          value-format="YYYY-MM-DD HH:mm:ss"
          style="width: 400px"
        />
        <el-button type="primary" @click="loadDataByTimeRange" :disabled="!timeRange">
          按时间查询
        </el-button>
        <el-button @click="resetFilter">重置</el-button>
      </div>

      <el-table :data="paginatedData" v-loading="loading" stripe max-height="600">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="gpsWeek" label="GPS 周" width="100" />
        <el-table-column prop="gpsTime" label="GPS 时间" width="120" />
        <el-table-column prop="latitude" label="纬度" width="120" />
        <el-table-column prop="longitude" label="经度" width="120" />
        <el-table-column prop="altitude" label="海拔" width="100" />
        <el-table-column prop="heading" label="航向角" width="100" />
        <el-table-column prop="pitch" label="俯仰角" width="100" />
        <el-table-column prop="roll" label="横滚角" width="100" />
        <el-table-column prop="velocityEast" label="东向速度" width="100" />
        <el-table-column prop="velocityNorth" label="北向速度" width="100" />
        <el-table-column prop="velocityUp" label="天向速度" width="100" />
        <el-table-column prop="baselineLength" label="基线长度" width="100" />
        <el-table-column prop="nsvNum" label="卫星数" width="100" />
        <el-table-column prop="status" label="状态" width="100" />
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="viewDetail(row)">
              查看详情
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-model:current-page="page"
        v-model:page-size="pageSize"
        :total="total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next, jumper"
        class="pagination"
      />
    </el-card>

    <el-drawer v-model="drawerVisible" title="GNSS 数据详情" size="50%">
      <div v-if="currentData" class="data-detail">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="ID">{{ currentData.id }}</el-descriptions-item>
          <el-descriptions-item label="GPS 周">{{ currentData.gpsWeek }}</el-descriptions-item>
          <el-descriptions-item label="GPS 时间">{{ currentData.gpsTime }}</el-descriptions-item>
          <el-descriptions-item label="纬度">{{ currentData.latitude }}</el-descriptions-item>
          <el-descriptions-item label="经度">{{ currentData.longitude }}</el-descriptions-item>
          <el-descriptions-item label="海拔">{{ currentData.altitude }}</el-descriptions-item>
          <el-descriptions-item label="航向角">{{ currentData.heading }}</el-descriptions-item>
          <el-descriptions-item label="俯仰角">{{ currentData.pitch }}</el-descriptions-item>
          <el-descriptions-item label="横滚角">{{ currentData.roll }}</el-descriptions-item>
          <el-descriptions-item label="东向速度">{{ currentData.velocityEast }}</el-descriptions-item>
          <el-descriptions-item label="北向速度">{{ currentData.velocityNorth }}</el-descriptions-item>
          <el-descriptions-item label="天向速度">{{ currentData.velocityUp }}</el-descriptions-item>
          <el-descriptions-item label="基线长度">{{ currentData.baselineLength }}</el-descriptions-item>
          <el-descriptions-item label="卫星数">{{ currentData.nsvNum }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ currentData.status }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ currentData.createTime }}</el-descriptions-item>
        </el-descriptions>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { ElMessage, ElMessageBox } from 'element-plus'
import type { UploadFile } from 'element-plus'
import type { GnssData, GnssParseResult } from '~/composables/useICVApi'

const api = useICVApi()

const uploading = ref(false)
const deleting = ref(false)
const loading = ref(false)
const parseResult = ref<GnssParseResult | null>(null)

// 数据列表（后端暂无分页，前端模拟）
const allData = ref<GnssData[]>([])
const page = ref(1)
const pageSize = ref(20)

// 时间范围筛选
const timeRange = ref<[string, string] | null>(null)

// 详情抽屉
const drawerVisible = ref(false)
const currentData = ref<GnssData | null>(null)

const total = computed(() => allData.value.length)

const paginatedData = computed(() => {
  const start = (page.value - 1) * pageSize.value
  const end = start + pageSize.value
  return allData.value.slice(start, end)
})

const handleFileChange = async (file: UploadFile) => {
  if (!file.raw) return

  uploading.value = true
  parseResult.value = null
  try {
    const result = await api.uploadGnssFile(file.raw)
    parseResult.value = result
    ElMessage.success(`上传成功！保存 ${result.savedCount} 条数据`)
    await loadAllData()
  } catch (error: any) {
    ElMessage.error(error.message || '上传失败')
  } finally {
    uploading.value = false
  }
}

const loadAllData = async () => {
  loading.value = true
  try {
    allData.value = await api.listAllGnssData()
  } catch (error: any) {
    ElMessage.error(error.message || '加载失败')
  } finally {
    loading.value = false
  }
}

const loadDataByTimeRange = async () => {
  if (!timeRange.value) return

  loading.value = true
  try {
    allData.value = await api.listGnssDataByTimeRange(timeRange.value[0], timeRange.value[1])
    page.value = 1
  } catch (error: any) {
    ElMessage.error(error.message || '查询失败')
  } finally {
    loading.value = false
  }
}

const resetFilter = () => {
  timeRange.value = null
  page.value = 1
  loadAllData()
}

const handleDeleteAll = async () => {
  try {
    await ElMessageBox.confirm(
      '此操作将永久删除所有 GNSS 数据，是否继续？',
      '警告',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning',
      }
    )

    deleting.value = true
    const result = await api.deleteAllGnssData()
    ElMessage.success(`已删除 ${result.deletedCount} 条数据`)
    allData.value = []
    parseResult.value = null
  } catch (error: any) {
    if (error !== 'cancel') {
      ElMessage.error(error.message || '删除失败')
    }
  } finally {
    deleting.value = false
  }
}

const viewDetail = (data: GnssData) => {
  currentData.value = data
  drawerVisible.value = true
}

onMounted(() => {
  loadAllData()
})
</script>

<style scoped>
.admin-gnss {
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

.header-actions {
  display: flex;
  gap: 12px;
}

.page-title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
  color: #303133;
}

.result-card {
  background: #f0f9ff;
  border-color: #409eff;
}

.result-title {
  margin: 0 0 16px 0;
  font-size: 16px;
  font-weight: 600;
  color: #303133;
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

.data-detail {
  padding: 16px;
}
</style>
