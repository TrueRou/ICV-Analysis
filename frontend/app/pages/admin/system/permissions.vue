<script setup lang="ts">
import type { PermissionResponse } from '~/composables/useICVApi'
import { ElMessage } from 'element-plus'
import { onMounted, reactive, ref } from 'vue'
import { useICVApi } from '~/composables/useICVApi'

definePageMeta({
    layout: 'admin',
})

const api = useICVApi()

const loading = ref(false)
const saving = ref(false)
const records = ref<PermissionResponse[]>([])

const editVisible = ref(false)
const isEdit = ref(false)
const currentPermission = ref<PermissionResponse | null>(null)
const editForm = reactive({ code: '', name: '', description: '' })
const editFormRef = ref()

const rules = {
    code: [{ required: true, message: '请输入权限编码', trigger: 'blur' }],
    name: [{ required: true, message: '请输入权限名称', trigger: 'blur' }],
}

async function loadPermissions() {
    loading.value = true
    try {
        records.value = await api.listPermissions()
    }
    catch (error: any) {
        ElMessage.error(error?.message || '加载权限列表失败')
    }
    finally {
        loading.value = false
    }
}

function showCreate() {
    isEdit.value = false
    editForm.code = ''
    editForm.name = ''
    editForm.description = ''
    editVisible.value = true
}

function showEdit(perm: PermissionResponse) {
    isEdit.value = true
    currentPermission.value = perm
    editForm.code = perm.code
    editForm.name = perm.name
    editForm.description = perm.description || ''
    editVisible.value = true
}

async function handleSave() {
    saving.value = true
    try {
        if (isEdit.value) {
            await api.updatePermission(currentPermission.value!.id, {
                name: editForm.name,
                description: editForm.description || undefined,
            })
            ElMessage.success('更新成功')
        }
        else {
            await api.createPermission({
                code: editForm.code,
                name: editForm.name,
                description: editForm.description || undefined,
            })
            ElMessage.success('创建成功')
        }
        editVisible.value = false
        loadPermissions()
    }
    catch (error: any) {
        ElMessage.error(error?.message || '操作失败')
    }
    finally {
        saving.value = false
    }
}

async function handleDelete(id: number) {
    try {
        await api.deletePermission(id)
        ElMessage.success('删除成功')
        loadPermissions()
    }
    catch (error: any) {
        ElMessage.error(error?.message || '删除失败')
    }
}

onMounted(() => {
    loadPermissions()
})
</script>

<template>
    <ElCard shadow="never">
        <template #header>
            <div class="card-header">
                <div class="card-title">
                    权限管理
                </div>
                <ElButton type="primary" @click="showCreate">
                    新建权限
                </ElButton>
            </div>
        </template>

        <ElTable v-loading="loading" :data="records" border stripe style="width: 100%">
            <ElTableColumn prop="id" label="ID" width="80" />
            <ElTableColumn prop="code" label="权限编码" min-width="200" />
            <ElTableColumn prop="name" label="权限名称" min-width="150" />
            <ElTableColumn prop="description" label="描述" min-width="300" />
            <ElTableColumn label="操作" width="150" fixed="right">
                <template #default="scope">
                    <ElButton link type="primary" @click="showEdit(scope.row)">
                        编辑
                    </ElButton>
                    <ElPopconfirm title="确认删除该权限？" @confirm="handleDelete(scope.row.id)">
                        <template #reference>
                            <ElButton link type="danger">
                                删除
                            </ElButton>
                        </template>
                    </ElPopconfirm>
                </template>
            </ElTableColumn>
        </ElTable>

        <ElDialog v-model="editVisible" :title="isEdit ? '编辑权限' : '新建权限'" width="500px">
            <ElForm ref="editFormRef" :model="editForm" :rules="rules" label-width="100px">
                <ElFormItem v-if="!isEdit" label="权限编码" prop="code">
                    <ElInput v-model="editForm.code" placeholder="如: report:export:custom" />
                </ElFormItem>
                <ElFormItem label="权限名称" prop="name">
                    <ElInput v-model="editForm.name" placeholder="如: 自定义导出" />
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
</style>
