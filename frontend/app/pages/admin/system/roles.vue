<script setup lang="ts">
import type { PermissionResponse, RoleResponse } from '~/composables/useICVApi'
import { ElMessage } from 'element-plus'
import { onMounted, reactive, ref } from 'vue'
import { useICVApi } from '~/composables/useICVApi'

definePageMeta({
    layout: 'admin',
})

const api = useICVApi()

const loading = ref(false)
const saving = ref(false)
const records = ref<(RoleResponse & { permissions?: PermissionResponse[] })[]>([])
const allPermissions = ref<PermissionResponse[]>([])

const editVisible = ref(false)
const permVisible = ref(false)
const isEdit = ref(false)
const currentRole = ref<RoleResponse | null>(null)
const editForm = reactive({ code: '', name: '', description: '' })
const selectedPermIds = ref<number[]>([])

const editFormRef = ref()
const rules = {
    code: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
    name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
}

async function loadRoles() {
    loading.value = true
    try {
        const roles = await api.listRoles()
        const rolesWithPerms = await Promise.all(
            roles.map(async (role) => {
                try {
                    const perms = await api.getRolePermissions(role.id)
                    return { ...role, permissions: perms }
                }
                catch {
                    return { ...role, permissions: [] }
                }
            }),
        )
        records.value = rolesWithPerms
    }
    catch (error: any) {
        ElMessage.error(error?.message || '加载角色列表失败')
    }
    finally {
        loading.value = false
    }
}

async function loadPermissions() {
    try {
        allPermissions.value = await api.listPermissions()
    }
    catch (error: any) {
        ElMessage.error(error?.message || '加载权限列表失败')
    }
}

function showCreate() {
    isEdit.value = false
    editForm.code = ''
    editForm.name = ''
    editForm.description = ''
    editVisible.value = true
}

function showEdit(role: RoleResponse) {
    isEdit.value = true
    currentRole.value = role
    editForm.code = role.code
    editForm.name = role.name
    editForm.description = role.description || ''
    editVisible.value = true
}

async function handleSave() {
    saving.value = true
    try {
        if (isEdit.value) {
            await api.updateRole(currentRole.value!.id, {
                name: editForm.name,
                description: editForm.description || undefined,
            })
            ElMessage.success('更新成功')
        }
        else {
            await api.createRole({
                code: editForm.code,
                name: editForm.name,
                description: editForm.description || undefined,
            })
            ElMessage.success('创建成功')
        }
        editVisible.value = false
        loadRoles()
    }
    catch (error: any) {
        ElMessage.error(error?.message || '操作失败')
    }
    finally {
        saving.value = false
    }
}

async function showPermissions(role: RoleResponse) {
    currentRole.value = role
    try {
        const perms = await api.getRolePermissions(role.id)
        selectedPermIds.value = perms.map(p => p.id)
        permVisible.value = true
    }
    catch (error: any) {
        ElMessage.error(error?.message || '加载权限列表失败')
    }
}

async function handleAssignPermissions() {
    saving.value = true
    try {
        await api.assignRolePermissions(currentRole.value!.id, selectedPermIds.value)
        ElMessage.success('权限分配成功')
        permVisible.value = false
        loadRoles()
    }
    catch (error: any) {
        ElMessage.error(error?.message || '权限分配失败')
    }
    finally {
        saving.value = false
    }
}

async function handleDelete(id: number) {
    try {
        await api.deleteRole(id)
        ElMessage.success('删除成功')
        loadRoles()
    }
    catch (error: any) {
        ElMessage.error(error?.message || '删除失败')
    }
}

onMounted(() => {
    loadRoles()
    loadPermissions()
})
</script>

<template>
    <ElCard shadow="never">
        <template #header>
            <div class="card-header">
                <div class="card-title">
                    角色管理
                </div>
                <ElButton type="primary" @click="showCreate">
                    新建角色
                </ElButton>
            </div>
        </template>

        <ElTable v-loading="loading" :data="records" border stripe style="width: 100%">
            <ElTableColumn prop="id" label="ID" width="80" />
            <ElTableColumn prop="code" label="角色编码" min-width="150" />
            <ElTableColumn prop="name" label="角色名称" min-width="150" />
            <ElTableColumn prop="description" label="描述" min-width="250" />
            <ElTableColumn label="权限" min-width="300">
                <template #default="scope">
                    <ElTag v-for="perm in scope.row.permissions" :key="perm.id" size="small" class="mr-2 mb-2">
                        {{ perm.name }}
                    </ElTag>
                    <span v-if="!scope.row.permissions?.length" class="text-gray">-</span>
                </template>
            </ElTableColumn>
            <ElTableColumn label="操作" width="250" fixed="right">
                <template #default="scope">
                    <ElButton link type="primary" @click="showPermissions(scope.row)">
                        分配权限
                    </ElButton>
                    <ElButton link type="primary" @click="showEdit(scope.row)">
                        编辑
                    </ElButton>
                    <ElPopconfirm v-if="scope.row.code !== 'admin'" title="确认删除该角色？" @confirm="handleDelete(scope.row.id)">
                        <template #reference>
                            <ElButton link type="danger">
                                删除
                            </ElButton>
                        </template>
                    </ElPopconfirm>
                </template>
            </ElTableColumn>
        </ElTable>

        <ElDialog v-model="editVisible" :title="isEdit ? '编辑角色' : '新建角色'" width="500px">
            <ElForm ref="editFormRef" :model="editForm" :rules="rules" label-width="100px">
                <ElFormItem v-if="!isEdit" label="角色编码" prop="code">
                    <ElInput v-model="editForm.code" placeholder="如: editor" />
                </ElFormItem>
                <ElFormItem label="角色名称" prop="name">
                    <ElInput v-model="editForm.name" placeholder="如: 编辑员" />
                </ElFormItem>
                <ElFormItem label="描述">
                    <ElInput v-model="editForm.description" type="textarea" :rows="2" />
                </ElFormItem>
            </ElForm>
            <template #footer>
                <ElButton @click="editVisible = false">
                    取消
                </ElButton>
                <ElButton type="primary" :loading="saving" @click="handleSave">
                    保存
                </ElButton>
            </template>
        </ElDialog>

        <ElDialog v-model="permVisible" title="分配权限" width="600px">
            <ElForm label-width="100px">
                <ElFormItem label="角色">
                    <ElInput :model-value="`${currentRole?.name} (${currentRole?.code})`" disabled />
                </ElFormItem>
                <ElFormItem label="权限">
                    <ElCheckboxGroup v-model="selectedPermIds">
                        <ElCheckbox v-for="perm in allPermissions" :key="perm.id" :value="perm.id">
                            {{ perm.name }} ({{ perm.code }})
                        </ElCheckbox>
                    </ElCheckboxGroup>
                </ElFormItem>
            </ElForm>
            <template #footer>
                <ElButton @click="permVisible = false">
                    取消
                </ElButton>
                <ElButton type="primary" :loading="saving" @click="handleAssignPermissions">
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
.text-gray {
  color: #999;
}
.mr-2 {
  margin-right: 4px;
}
.mb-2 {
  margin-bottom: 4px;
}
</style>
