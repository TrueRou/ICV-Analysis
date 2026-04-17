<template>
  <NuxtLayout name="admin">
    <ElCard shadow="never">
      <template #header>
        <div class="page-header">
          <div>
            <div class="page-title">用户角色分配</div>
            <div class="page-subtitle">查询用户列表，查看目标用户权限并分配角色</div>
          </div>
          <ElSpace>
            <ElButton @click="router.push('/admin/rbac')">返回 RBAC 管理</ElButton>
            <ElButton :loading="loading.users || loading.access" @click="reloadAll">刷新</ElButton>
          </ElSpace>
        </div>
      </template>

      <ElRow :gutter="16">
        <ElCol :span="9">
          <ElForm inline class="toolbar">
            <ElFormItem label="用户查询">
              <ElInput v-model="userQuery.keyword" placeholder="输入用户ID/用户名/邮箱" clearable style="width: 260px" />
            </ElFormItem>
            <ElFormItem>
              <ElSpace>
                <ElButton type="primary" @click="loadUsers">查询</ElButton>
                <ElButton @click="resetQuery">重置</ElButton>
              </ElSpace>
            </ElFormItem>
          </ElForm>

          <ElTable
            v-loading="loading.users"
            :data="usersPage.items"
            border
            stripe
            highlight-current-row
            style="width: 100%"
            :row-class-name="tableRowClassName"
            @row-click="selectUser"
          >
            <ElTableColumn prop="id" label="ID" width="72" />
            <ElTableColumn label="用户信息" min-width="220">
              <template #default="scope">
                <div class="user-main-cell">
                  <div class="user-name">{{ scope.row.username }}</div>
                  <div class="user-meta">{{ scope.row.email }}</div>
                </div>
              </template>
            </ElTableColumn>
          </ElTable>

          <div class="pagination-wrap">
            <ElPagination v-model:current-page="userQuery.page" v-model:page-size="userQuery.size" :total="usersPage.total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" @change="loadUsers" />
          </div>
        </ElCol>

        <ElCol :span="15">
          <ElCard v-if="selectedUser" shadow="never" class="user-detail-card">
            <template #header>
              <div class="detail-header">
                <div>
                  <div class="selected-title">{{ selectedUser.username }}</div>
                  <div class="selected-subtitle">ID: {{ selectedUser.id }} · {{ selectedUser.email }}</div>
                </div>
                <ElButton type="primary" :loading="loading.access" @click="loadAccess">刷新权限</ElButton>
              </div>
            </template>

            <ElRow :gutter="12">
              <ElCol :span="12">
                <ElCard shadow="never" class="summary-card">
                  <div class="summary-label">角色数</div>
                  <div class="summary-value">{{ userAccess?.roles.length || 0 }}</div>
                </ElCard>
              </ElCol>
              <ElCol :span="12">
                <ElCard shadow="never" class="summary-card">
                  <div class="summary-label">权限数</div>
                  <div class="summary-value">{{ userAccess?.permissions.length || 0 }}</div>
                </ElCard>
              </ElCol>
            </ElRow>

            <div class="action-bar">
              <ElButton @click="roleDialogVisible = true">查看当前角色</ElButton>
              <ElButton @click="permissionDialogVisible = true">查看权限概览</ElButton>
              <ElButton type="primary" @click="roleAssignDialogVisible = true">分配角色</ElButton>
            </div>
          </ElCard>
          <ElEmpty v-else description="请选择一个用户查看权限并分配角色" />
        </ElCol>
      </ElRow>
    </ElCard>

    <ElDialog v-model="roleDialogVisible" title="当前用户角色" width="720px">
      <ElSpace v-if="userAccess?.roles?.length" wrap>
        <ElTag v-for="role in userAccess?.roles || []" :key="role.id" type="success">{{ role.code }} · {{ role.name }}</ElTag>
      </ElSpace>
      <ElEmpty v-else description="该用户暂无角色" />
    </ElDialog>

    <ElDialog v-model="permissionDialogVisible" title="权限概览" width="720px">
      <ElAlert type="info" show-icon :closable="false" class="permission-note">
        当前权限为该用户所有角色汇总后的结果，用于快速判断访问范围，不按角色逐项拆分展示。
      </ElAlert>
      <ElSpace wrap>
        <ElTag v-for="permission in (userAccess?.permissions || [])" :key="permission" type="info">{{ permission }}</ElTag>
      </ElSpace>
    </ElDialog>

    <ElDialog v-model="roleAssignDialogVisible" title="分配角色" width="920px">
      <div class="role-transfer-header">
        <span>选择需要分配给当前用户的角色</span>
        <ElSpace>
          <ElButton size="small" @click="refreshRoleSelection">刷新选择</ElButton>
          <ElButton size="small" @click="selectAllRoles">全选</ElButton>
          <ElButton size="small" @click="clearSelectedRoles">清空</ElButton>
        </ElSpace>
      </div>
      <ElTransfer v-model="selectedRoleIds" filterable :filter-method="transferFilterMethod" :data="roleTransferData" :titles="['全部角色', '已分配角色']" :props="{ key: 'key', label: 'label' }" />
      <template #footer>
        <ElSpace>
          <ElButton @click="roleAssignDialogVisible = false">取消</ElButton>
          <ElButton type="primary" :loading="savingRoles" @click="saveRoles">保存角色分配</ElButton>
        </ElSpace>
      </template>
    </ElDialog>
  </NuxtLayout>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { useICVApi, type PageResponse, type RoleResponse, type UserAccessResponse, type UserResponse } from '~/composables/useICVApi'

definePageMeta({ layout: 'admin' })

const router = useRouter()
const api = useICVApi()
const loading = reactive({ users: false, access: false })
const savingRoles = ref(false)
const usersPage = ref<PageResponse<UserResponse>>({ page: 1, size: 20, total: 0, items: [] })
const selectedUser = ref<UserResponse | null>(null)
const userAccess = ref<UserAccessResponse | null>(null)
const allRoles = ref<RoleResponse[]>([])
const selectedRoleIds = ref<number[]>([])
const roleDialogVisible = ref(false)
const permissionDialogVisible = ref(false)
const roleAssignDialogVisible = ref(false)
const userQuery = reactive({ keyword: '', page: 1, size: 20 })
const roleTransferData = computed(() => allRoles.value.map(role => ({ key: role.id, label: `${role.code} · ${role.name}` })))
const transferFilterMethod = (query: string, item: any) => !query || String(item.label || '').toLowerCase().includes(query.toLowerCase())
const tableRowClassName = ({ row }: { row: UserResponse }) => (selectedUser.value?.id === row.id ? 'is-selected-user' : '')

const loadUsers = async () => {
  loading.users = true
  try {
    usersPage.value = await api.pageUsers({ page: userQuery.page, size: userQuery.size, keyword: userQuery.keyword || undefined })
    if (!selectedUser.value && usersPage.value.items.length)
      await selectUser(usersPage.value.items[0])
  }
  catch (error: any) {
    ElMessage.error(error?.message || '用户列表加载失败')
  }
  finally {
    loading.users = false
  }
}

const loadRoles = async () => {
  try {
    allRoles.value = await api.listRoles()
  }
  catch (error: any) {
    ElMessage.error(error?.message || '角色列表加载失败')
  }
}

const loadAccess = async () => {
  if (!selectedUser.value) return
  loading.access = true
  try {
    userAccess.value = await api.getUserAccess(selectedUser.value.id)
    selectedRoleIds.value = userAccess.value.roles.map(role => role.id)
  }
  catch (error: any) {
    ElMessage.error(error?.message || '用户权限加载失败')
  }
  finally {
    loading.access = false
  }
}

const selectUser = async (row: UserResponse) => {
  selectedUser.value = row
  await loadAccess()
}

const refreshRoleSelection = async () => {
  await loadAccess()
}

const selectAllRoles = () => {
  selectedRoleIds.value = roleTransferData.value.map(role => role.key)
}

const clearSelectedRoles = () => {
  selectedRoleIds.value = []
}

const saveRoles = async () => {
  if (!selectedUser.value) return
  savingRoles.value = true
  try {
    await api.assignUserRoles(selectedUser.value.id, selectedRoleIds.value)
    ElMessage.success('用户角色已更新')
    await loadAccess()
  }
  catch (error: any) {
    ElMessage.error(error?.message || '保存角色分配失败')
  }
  finally {
    savingRoles.value = false
  }
}

const resetQuery = async () => {
  userQuery.keyword = ''
  userQuery.page = 1
  await loadUsers()
}

const reloadAll = async () => {
  await Promise.all([loadRoles(), loadUsers()])
}

onMounted(reloadAll)
</script>

<style scoped>
.page-header { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; }
.page-title { font-size: 20px; font-weight: 700; color: #303133; }
.page-subtitle { margin-top: 4px; color: #909399; font-size: 13px; }
.toolbar { margin-bottom: 12px; }
.user-detail-card { min-height: 640px; }
.detail-header { display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.selected-title { font-size: 16px; font-weight: 700; }
.selected-subtitle { margin-top: 2px; font-size: 12px; color: #909399; }
.user-main-cell { display: flex; flex-direction: column; gap: 4px; }
.user-name { font-size: 14px; font-weight: 600; color: #303133; line-height: 1.4; }
.user-meta { font-size: 12px; color: #909399; line-height: 1.4; word-break: break-all; }
.summary-card { border: 1px solid #ebeef5; background: #fafafa; }
.summary-label { font-size: 12px; color: #909399; }
.summary-value { margin-top: 4px; font-size: 22px; font-weight: 700; color: #303133; }
.section-title { margin: 16px 0 8px; font-weight: 700; }
.action-bar { margin-top: 18px; display: flex; flex-wrap: wrap; gap: 10px; }
.permission-note { margin-bottom: 10px; }
.permission-preview { margin-bottom: 4px; }
.role-transfer-header { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 12px; }
.preview-grid { display: grid; gap: 10px; }
.preview-card { border: 1px solid #ebeef5; }
.preview-title { font-weight: 700; }
.preview-subtitle { margin-top: 2px; font-size: 12px; color: #909399; }
.preview-tags { margin-top: 8px; display: flex; flex-wrap: wrap; gap: 6px; }
.footer-actions { margin-top: 16px; display: flex; justify-content: flex-end; }
.pagination-wrap { margin-top: 16px; display: flex; justify-content: flex-end; }
:deep(.is-selected-user > td) { background: var(--el-color-primary-light-9) !important; }
:deep(.el-transfer) { margin-top: 4px; }
</style>
