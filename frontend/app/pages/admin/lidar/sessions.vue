<template>
  <ElCard shadow="never">
    <template #header><div class="card-title">激光雷达扫描记录</div></template>

    <ElForm inline>
      <ElFormItem label="捕获文件">
        <ElInput v-model="query.captureFile" placeholder="capture 文件名" clearable />
      </ElFormItem>
      <ElFormItem label="开始时间">
        <ElDatePicker v-model="query.startTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="开始时间" />
      </ElFormItem>
      <ElFormItem label="结束时间">
        <ElDatePicker v-model="query.endTime" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="结束时间" />
      </ElFormItem>
      <ElFormItem>
        <ElButton type="primary" @click="loadSessions">查询</ElButton>
      </ElFormItem>
    </ElForm>

    <ElTable v-loading="loading" :data="sessions" style="width: 100%">
      <ElTableColumn prop="scanId" label="ScanID" width="100" />
      <ElTableColumn prop="captureFile" label="捕获文件" min-width="200" show-overflow-tooltip />
      <ElTableColumn prop="totalPackets" label="包数" width="100" />
      <ElTableColumn prop="totalFrames" label="帧数" width="100" />
      <ElTableColumn prop="totalPoints" label="点数" width="120" />
      <ElTableColumn prop="importTime" label="导入时间" min-width="180" />
      <ElTableColumn label="操作" width="240">
        <template #default="scope">
          <ElSpace>
            <ElButton link type="primary" @click="useSession(scope.row.scanId)">设为当前扫描</ElButton>
            <ElButton link @click="router.push('/admin/lidar/realtime?scanId=' + scope.row.scanId)">查看详情</ElButton>
          </ElSpace>
        </template>
      </ElTableColumn>
    </ElTable>

    <div class="pagination-wrap">
      <ElPagination
        v-model:current-page="pager.page"
        v-model:page-size="pager.pageSize"
        :total="pager.total"
        :page-sizes="[10, 20, 50, 100]"
        layout="total, sizes, prev, pager, next"
        @change="loadSessions"
      />
    </div>
  </ElCard>
</template>

<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useICVApi } from '~/composables/useICVApi'

const api = useICVApi()
const router = useRouter()

const loading = ref(false)
const sessions = ref<any[]>([])
const query = reactive({ captureFile: '', startTime: '', endTime: '' })
const pager = reactive({ page: 1, pageSize: 20, total: 0 })

const loadSessions = async () => {
  loading.value = true
  try {
    const data = await api.listLidarScans({
      captureFile: query.captureFile || undefined,
      startTime: query.startTime || undefined,
      endTime: query.endTime || undefined,
      page: pager.page,
      pageSize: pager.pageSize
    })
    sessions.value = data.items || []
    pager.total = data.total || 0
  }
  catch (error: any) {
    ElMessage.error(error?.message || '扫描记录加载失败')
  }
  finally {
    loading.value = false
  }
}

const useSession = (scanId: number) => {
  router.push(`/admin/lidar/objects?scanId=${scanId}`)
  ElMessage.success('已设置当前扫描')
}

onMounted(loadSessions)
</script>

<style scoped>
.card-title {
  font-weight: 700;
}

.pagination-wrap {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
</style>
