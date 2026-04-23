<script setup lang="ts">
import type { RoleResponse, UserResponse } from '~/composables/useICVApi'
import { ElMessage } from 'element-plus'
import { onMounted, reactive, ref } from 'vue'
import { useICVApi } from '~/composables/useICVApi'

definePageMeta({
    layout: 'admin',
})

const api = useICVApi()
const auth = useAuth()

const loading = ref(false)
const saving = ref(false)
const records = ref<(UserResponse & { roles?: RoleResponse[] })[]>([])
const allRoles = ref<RoleResponse[]>([])

const query = reactive({
    page: 1,
    pageSize: 20,
    total: 0,
    username: '',
})

const editVisible = ref(false)
const rolesVisible = ref(false)
const currentUser = ref<UserResponse | null>(null)
const editForm = reactive({ email: '', password: '' })
const selectedRoleIds = ref<number[]>([])

const editFormRef = ref()

async function loadUsers() {
    loading.value = true
    try {
        const result = await api.listUsers({ page: query.page, pageSize: query.pageSize, username: query.username })
        query.total = result.total

        const usersWithRoles = await Promise.all(
            result.items.map(async (user) => {
                try {
                    const roles = await api.getUserRoles(user.id)
                    return { ...user, roles }
                }
                catch {
                    return { ...user, roles: [] }
                }
            }),
        )
        records.value = usersWithRoles
    }
    catch (error: any) {
        ElMessage.error(error?.message || '加载用户列表失败')
    }
    finally {
        loading.value = false
    }
}

async function loadRoles() {
    try {
        allRoles.value = await api.listRoles()
    }
    catch (error: any) {
        ElMessage.error(error?.message || '加载角色列表失败')
    }
}

function onSearch() {
    query.page = 1
    loadUsers()
}

function resetFilters() {
    query.username = ''
    query.page = 1
    loadUsers()
}

function refreshPage() {
    loadUsers()
}

function showEdit(user: UserResponse) {
    currentUser.value = user
    editForm.email = user.email || ''
    editForm.password = ''
    editVisible.value = true
}

async function handleEdit() {
    saving.value = true
    try {
        await api.updateUser(currentUser.value!.id, {
            email: editForm.email || undefined,
            password: editForm.password || undefined,
        })
        ElMessage.success('更新成功')
        editVisible.value = false
        loadUsers()
    }
    catch (error: any) {
        ElMessage.error(error?.message || '更新失败')
    }
    finally {
        saving.value = false
    }
}

async function showAssignRoles(user: UserResponse) {
    currentUser.value = user
    try {
        const roles = await api.getUserRoles(user.id)
        selectedRoleIds.value = roles.map(r => r.id)
        rolesVisible.value = true
    }
    catch (error: any) {
        ElMessage.error(error?.message || '加载用户角色失败')
    }
}

async function handleAssignRoles() {
    saving.value = true
    try {
        await api.assignUserRoles(currentUser.value!.id, selectedRoleIds.value)
        ElMessage.success('角色分配成功')
        rolesVisible.value = false
        loadUsers()
    }
    catch (error: any) {
        ElMessage.error(error?.message || '角色分配失败')
    }
    finally {
        saving.value = false
    }
}

async function handleDelete(id: number) {
    try {
        await api.deleteUser(id)
        ElMessage.success('删除成功')
        loadUsers()
    }
    catch (error: any) {
        ElMessage.error(error?.message || '删除失败')
    }
}

onMounted(() => {
    loadUsers()
    loadRoles()
})
</script>

<template>
    <ElCard shadow="never">
        <template #header>
            <div class="card-header">
                <div class="card-title">
                    用户管理
                </div>
            </div>
        </template>

        <ElForm inline class="filter-form">
            <ElFormItem label="用户名">
                <ElInput v-model="query.username" placeholder="搜索用户名" clearable @clear="onSearch" />
            </ElFormItem>
            <ElFormItem>
                <ElSpace>
                    <ElButton type="primary" :loading="loading" @click="onSearch">
                        查询
                    </ElButton>
                    <ElButton @click="resetFilters">
                        重置
                    </ElButton>
                </ElSpace>
            </ElFormItem>
        </ElForm>

        <ElTable v-loading="loading" :data="records" border stripe style="width: 100%">
            <ElTableColumn prop="id" label="ID" width="80" />
            <ElTableColumn prop="username" label="用户名" min-width="150" />
            <ElTableColumn prop="email" label="邮箱" min-width="200" />
            <ElTableColumn label="角色" min-width="200">
                <template #default="scope">
                    <ElTag v-for="role in scope.row.roles" :key="role.id" size="small" class="mr-2">
                        {{ role.name }}
                    </ElTag>
                    <span v-if="!scope.row.roles?.length" class="text-gray">-</span>
                </template>
            </ElTableColumn>
            <ElTableColumn label="操作" width="200" fixed="right">
                <template #default="scope">
                    <ElButton link type="primary" @click="showAssignRoles(scope.row)">
                        分配角色
                    </ElButton>
                    <ElButton link type="primary" @click="showEdit(scope.row)">
                        编辑
                    </ElButton>
                    <ElPopconfirm title="确认删除该用户？" @confirm="handleDelete(scope.row.id)">
                        <template #reference>
                            <ElButton link type="danger">
                                删除
                            </ElButton>
                        </template>
                    </ElPopconfirm>
                </template>
            </ElTableColumn>
        </ElTable>

        <div class="pagination-wrap">
            <ElPagination
                v-model:current-page="query.page"
                v-model:page-size="query.pageSize"
                :total="query.total"
                :page-sizes="[10, 20, 50]"
                layout="total, sizes, prev, pager, next"
                @change="refreshPage"
            />
        </div>

        <ElDialog v-model="editVisible" title="编辑用户" width="500px">
            <ElForm ref="editFormRef" :model="editForm" label-width="80px">
                <ElFormItem label="邮箱">
                    <ElInput v-model="editForm.email" type="email" />
                </ElFormItem>
                <ElFormItem label="密码">
                    <ElInput v-model="editForm.password" type="password" show-password placeholder="留空则不修改" />
                </ElFormItem>
            </ElForm>
            <template #footer>
                <ElButton @click="editVisible = false">
                    取消
                </ElButton>
                <ElButton type="primary" :loading="saving" @click="handleEdit">
                    保存
                </ElButton>
            </template>
        </ElDialog>

        <ElDialog v-model="rolesVisible" title="分配角色" width="500px">
            <ElForm label-width="80px">
                <ElFormItem label="用户">
                    <ElInput :model-value="currentUser?.username" disabled />
                </ElFormItem>
                <ElFormItem label="角色">
                    <ElCheckboxGroup v-model="selectedRoleIds">
                        <ElCheckbox v-for="role in allRoles" :key="role.id" :value="role.id">
                            {{ role.name }} ({{ role.code }})
                        </ElCheckbox>
                    </ElCheckboxGroup>
                </ElFormItem>
            </ElForm>
            <template #footer>
                <ElButton @click="rolesVisible = false">
                    取消
                </ElButton>
                <ElButton type="primary" :loading="saving" @click="handleAssignRoles">
                    保存
                </ElButton>
            </template>
        </ElDialog>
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
.mr-2 {
  margin-right: 4px;
}
</style>
