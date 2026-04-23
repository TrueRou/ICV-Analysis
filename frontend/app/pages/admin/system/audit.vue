<script setup lang="ts">
import type { AuditLogResponse, LoginLogResponse } from '~/composables/useICVApi'
import { ElMessage } from 'element-plus'
import { onMounted, reactive, ref } from 'vue'
import { useICVApi } from '~/composables/useICVApi'
import { formatDateTime } from '~/utils/datetime'

definePageMeta({
    layout: 'admin',
})

const api = useICVApi()

const loading = ref(false)
const activeTab = ref('audit')
const records = ref<(AuditLogResponse | LoginLogResponse)[]>([])
const currentPage = ref(1)
const pageSize = ref(20)
const total = ref(0)

const query = reactive({
    action: '',
    userId: undefined as number | undefined,
})

const loginQuery = reactive({
    username: '',
    status: '',
})

function onTabChange() {
    currentPage.value = 1
    total.value = 0
    loadData()
}

async function loadData() {
    loading.value = true
    try {
        if (activeTab.value === 'audit') {
            const result = await api.listAuditLogs({
                page: currentPage.value,
                pageSize: pageSize.value,
                action: query.action || undefined,
                userId: query.userId,
            })
            records.value = result.items
            total.value = result.total
        }
        else {
            const result = await api.listLoginLogs({
                page: currentPage.value,
                pageSize: pageSize.value,
                username: loginQuery.username || undefined,
                status: loginQuery.status || undefined,
            })
            records.value = result.items
            total.value = result.total
        }
    }
    catch (error: any) {
        ElMessage.error(error?.message || '加载日志失败')
    }
    finally {
        loading.value = false
    }
}

function onSearch() {
    currentPage.value = 1
    loadData()
}

function resetFilters() {
    if (activeTab.value === 'audit') {
        query.action = ''
        query.userId = undefined
    }
    else {
        loginQuery.username = ''
        loginQuery.status = ''
    }
    currentPage.value = 1
    loadData()
}

onMounted(() => {
    loadData()
})
</script>

<template>
    <ElCard shadow="never">
        <template #header>
            <div class="card-header">
                <div class="card-title">
                    审计日志
                </div>
                <ElTabs v-model="activeTab" @tab-change="onTabChange">
                    <ElTabPane label="操作日志" name="audit" />
                    <ElTabPane label="登录日志" name="login" />
                </ElTabs>
            </div>
        </template>

        <ElForm v-if="activeTab === 'audit'" inline class="filter-form">
            <ElFormItem label="操作类型">
                <ElSelect v-model="query.action" placeholder="全部" clearable style="width: 150px">
                    <ElOption label="创建" value="CREATE" />
                    <ElOption label="更新" value="UPDATE" />
                    <ElOption label="删除" value="DELETE" />
                    <ElOption label="分配角色" value="ASSIGN_ROLE" />
                    <ElOption label="分配权限" value="ASSIGN_PERMISSION" />
                </ElSelect>
            </ElFormItem>
            <ElFormItem>
                <ElButton type="primary" :loading="loading" @click="onSearch">
                    查询
                </ElButton>
                <ElButton @click="resetFilters">
                    重置
                </ElButton>
            </ElFormItem>
        </ElForm>

        <ElForm v-else inline class="filter-form">
            <ElFormItem label="用户名">
                <ElInput v-model="loginQuery.username" placeholder="搜索用户名" clearable style="width: 150px" />
            </ElFormItem>
            <ElFormItem label="状态">
                <ElSelect v-model="loginQuery.status" placeholder="全部" clearable style="width: 150px">
                    <ElOption label="成功" value="SUCCESS" />
                    <ElOption label="失败" value="FAILED" />
                </ElSelect>
            </ElFormItem>
            <ElFormItem>
                <ElButton type="primary" :loading="loading" @click="onSearch">
                    查询
                </ElButton>
                <ElButton @click="resetFilters">
                    重置
                </ElButton>
            </ElFormItem>
        </ElForm>

        <ElTable v-loading="loading" :data="records" border stripe style="width: 100%">
            <ElTableColumn v-if="activeTab === 'audit'" prop="id" label="ID" width="80" />
            <ElTableColumn v-if="activeTab === 'audit'" prop="username" label="操作用户" width="120" />
            <ElTableColumn v-if="activeTab === 'audit'" prop="action" label="操作类型" width="120">
                <template #default="scope">
                    <ElTag v-if="scope.row.action === 'CREATE'" type="success" size="small">
                        创建
                    </ElTag>
                    <ElTag v-else-if="scope.row.action === 'UPDATE'" type="warning" size="small">
                        更新
                    </ElTag>
                    <ElTag v-else-if="scope.row.action === 'DELETE'" type="danger" size="small">
                        删除
                    </ElTag>
                    <ElTag v-else-if="scope.row.action === 'ASSIGN_ROLE'" type="info" size="small">
                        分配角色
                    </ElTag>
                    <ElTag v-else-if="scope.row.action === 'ASSIGN_PERMISSION'" type="info" size="small">
                        分配权限
                    </ElTag>
                    <span v-else>{{ scope.row.action }}</span>
                </template>
            </ElTableColumn>
            <ElTableColumn v-if="activeTab === 'audit'" prop="targetType" label="目标类型" width="120" />
            <ElTableColumn v-if="activeTab === 'audit'" prop="targetDesc" label="目标描述" min-width="150" />
            <ElTableColumn v-if="activeTab === 'audit'" prop="details" label="详情" min-width="200">
                <template #default="scope">
                    <span v-if="scope.row.details" class="details-text">{{ scope.row.details }}</span>
                    <span v-else class="text-gray">-</span>
                </template>
            </ElTableColumn>
            <ElTableColumn v-if="activeTab === 'audit'" prop="ipAddress" label="IP地址" width="150" />
            <ElTableColumn v-if="activeTab === 'audit'" label="时间" width="180">
                <template #default="scope">
                    {{ formatDateTime(scope.row.createdAt) }}
                </template>
            </ElTableColumn>

            <ElTableColumn v-if="activeTab === 'login'" prop="id" label="ID" width="80" />
            <ElTableColumn v-if="activeTab === 'login'" prop="username" label="用户名" width="150" />
            <ElTableColumn v-if="activeTab === 'login'" prop="loginStatus" label="登录状态" width="100">
                <template #default="scope">
                    <ElTag v-if="scope.row.loginStatus === 'SUCCESS'" type="success" size="small">
                        成功
                    </ElTag>
                    <ElTag v-else type="danger" size="small">
                        失败
                    </ElTag>
                </template>
            </ElTableColumn>
            <ElTableColumn v-if="activeTab === 'login'" prop="failureReason" label="失败原因" min-width="150">
                <template #default="scope">
                    <span v-if="scope.row.failureReason">{{ scope.row.failureReason }}</span>
                    <span v-else class="text-gray">-</span>
                </template>
            </ElTableColumn>
            <ElTableColumn v-if="activeTab === 'login'" prop="ipAddress" label="IP地址" width="150" />
            <ElTableColumn v-if="activeTab === 'login'" label="时间" width="180">
                <template #default="scope">
                    {{ formatDateTime(scope.row.createdAt) }}
                </template>
            </ElTableColumn>
        </ElTable>

        <div class="pagination-wrap">
            <ElPagination
                v-model:current-page="currentPage"
                v-model:page-size="pageSize"
                :total="total"
                :page-sizes="[10, 20, 50]"
                layout="total, sizes, prev, pager, next"
                @change="loadData"
            />
        </div>
    </ElCard>
</template>

<style scoped>
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.card-title {
  font-weight: 700;
}
.pagination-wrap {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}
.text-gray {
  color: #999;
}
.details-text {
  font-size: 12px;
  word-break: break-all;
}
</style>
