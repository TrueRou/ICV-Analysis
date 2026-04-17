<template>
  <NuxtLayout name="admin">
    <ElCard shadow="never">
      <template #header>
        <div class="page-header">
          <div>
            <div class="page-title">RBAC 管理</div>
            <div class="page-subtitle">管理角色、权限以及它们之间的绑定关系</div>
          </div>
          <ElSpace>
            <ElButton @click="router.push('/admin/rbac/users')">用户权限查询页</ElButton>
            <ElButton :loading="loading.roles || loading.permissions" @click="reloadAll">刷新</ElButton>
          </ElSpace>
        </div>
      </template>

      <ElTabs v-model="activeTab">
        <ElTabPane label="角色管理" name="roles">
          <ElRow :gutter="16">
            <ElCol :span="24">
              <ElForm inline class="toolbar">
                <ElFormItem label="搜索">
                  <ElInput v-model="roleQuery.keyword" placeholder="按编码、名称或描述搜索" clearable style="width: 260px" />
                </ElFormItem>
                <ElFormItem>
                  <ElSpace>
                    <ElButton type="primary" @click="loadRoles">查询</ElButton>
                    <ElButton @click="resetRoleQuery">重置</ElButton>
                    <ElButton type="success" plain @click="openRoleDialog()">新建角色</ElButton>
                  </ElSpace>
                </ElFormItem>
              </ElForm>

              <div style="width: 100%">
              <ElTable v-loading="loading.roles" :data="rolePage.items" border stripe>
                <ElTableColumn prop="id" label="ID" width="72" />
                <ElTableColumn label="角色信息" min-width="220">
                  <template #default="scope">
                    <div class="role-main-cell">
                      <div class="role-name">{{ scope.row.name }}</div>
                      <div class="role-code" v-html="highlightText(scope.row.code, roleQuery.keyword)"></div>
                    </div>
                  </template>
                </ElTableColumn>
                <ElTableColumn label="描述" min-width="260" show-overflow-tooltip>
                  <template #default="scope"><span v-html="highlightText(scope.row.description || '-', roleQuery.keyword)"></span></template>
                </ElTableColumn>
                <ElTableColumn label="操作" min-width="300">
                  <template #default="scope">
                    <ElSpace wrap>
                      <ElButton link type="primary" @click="openRolePermissionDialog(scope.row)">权限配置</ElButton>
                      <ElButton link type="primary" @click="openRoleDetail(scope.row)">详情</ElButton>
                      <ElButton link type="warning" @click="openRoleDialog(scope.row)">编辑</ElButton>
                      <ElPopconfirm :title="`确认删除角色 ${scope.row.name}？`" confirm-button-text="删除" confirm-button-type="danger" @confirm="removeRole(scope.row.id)">
                        <template #reference><ElButton link type="danger">删除</ElButton></template>
                      </ElPopconfirm>
                    </ElSpace>
                  </template>
                </ElTableColumn>
              </ElTable>

              <div class="pagination-wrap">
                <ElPagination v-model:current-page="roleQuery.page" v-model:page-size="roleQuery.size" :total="rolePage.total" :page-sizes="[10, 20, 50, 100]" layout="total, sizes, prev, pager, next" @change="loadRoles" />
              </div>
              </div>
            </ElCol>
          </ElRow>
        </ElTabPane>

        <ElTabPane label="权限管理" name="permissions">
          <ElRow :gutter="16">
            <ElCol :span="24">
              <ElForm inline class="toolbar">
                <ElFormItem label="搜索">
                  <ElInput v-model="permissionQuery.keyword" placeholder="按编码、名称或描述搜索" clearable style="width: 260px" />
                </ElFormItem>
                <ElFormItem>
                  <ElSpace>
                    <ElButton type="primary" @click="loadPermissions">查询</ElButton>
                    <ElButton @click="resetPermissionQuery">重置</ElButton>
                    <ElButton type="success" plain @click="openPermissionDialog()">新建权限</ElButton>
                  </ElSpace>
                </ElFormItem>
              </ElForm>

              <div style="width: 100%">
              <ElTable v-loading="loading.permissions" :data="permissionPage.items" border stripe>
                <ElTableColumn prop="id" label="ID" width="80" />
                <ElTableColumn label="编码" min-width="180">
                  <template #default="scope"><span v-html="highlightText(scope.row.code, permissionQuery.keyword)"></span></template>
                </ElTableColumn>
                <ElTableColumn label="名称" min-width="160">
                  <template #default="scope"><span v-html="highlightText(scope.row.name, permissionQuery.keyword)"></span></template>
                </ElTableColumn>
                <ElTableColumn label="描述" min-width="220" show-overflow-tooltip>
                  <template #default="scope"><span v-html="highlightText(scope.row.description || '-', permissionQuery.keyword)"></span></template>
                </ElTableColumn>
                <ElTableColumn label="操作" min-width="200">
                  <template #default="scope">
                    <ElSpace wrap>
                      <ElButton link type="primary" @click="openPermissionDetail(scope.row)">详情</ElButton>
                      <ElButton link type="warning" @click="openPermissionDialog(scope.row)">编辑</ElButton>
                      <ElPopconfirm :title="`确认删除权限 ${scope.row.name}？`" confirm-button-text="删除" confirm-button-type="danger" @confirm="removePermission(scope.row.id)">
                        <template #reference><ElButton link type="danger">删除</ElButton></template>
                      </ElPopconfirm>
                    </ElSpace>
                  </template>
                </ElTableColumn>
              </ElTable>

              <div class="pagination-wrap">
                <ElPagination v-model:current-page="permissionQuery.page" v-model:page-size="permissionQuery.size" :total="permissionPage.total" :page-sizes="[10, 20, 50, 100]" layout="total, sizes, prev, pager, next" @change="loadPermissions" />
              </div>
              </div>
            </ElCol>
          </ElRow>
        </ElTabPane>
      </ElTabs>
    </ElCard>

    <ElDialog v-model="roleDialog.visible" :title="roleDialog.id ? '编辑角色' : '新建角色'" width="560px">
      <ElForm ref="roleFormRef" :model="roleDialog.form" :rules="roleRules" label-width="90px">
        <ElFormItem label="编码" prop="code"><ElInput v-model="roleDialog.form.code" placeholder="例如：operator" /></ElFormItem>
        <ElFormItem label="名称" prop="name"><ElInput v-model="roleDialog.form.name" placeholder="角色名称" /></ElFormItem>
        <ElFormItem label="描述" prop="description"><ElInput v-model="roleDialog.form.description" type="textarea" :rows="3" placeholder="可选" /></ElFormItem>
      </ElForm>
      <template #footer><ElSpace><ElButton @click="roleDialog.visible = false">取消</ElButton><ElButton type="primary" :loading="savingRole" @click="saveRole">保存</ElButton></ElSpace></template>
    </ElDialog>

    <ElDialog v-model="permissionDialog.visible" :title="permissionDialog.id ? '编辑权限' : '新建权限'" width="560px">
      <ElForm ref="permissionFormRef" :model="permissionDialog.form" :rules="permissionRules" label-width="90px">
        <ElFormItem label="编码" prop="code"><ElInput v-model="permissionDialog.form.code" placeholder="例如：user:access" /></ElFormItem>
        <ElFormItem label="名称" prop="name"><ElInput v-model="permissionDialog.form.name" placeholder="权限名称" /></ElFormItem>
        <ElFormItem label="描述" prop="description"><ElInput v-model="permissionDialog.form.description" type="textarea" :rows="3" placeholder="可选" /></ElFormItem>
      </ElForm>
      <template #footer><ElSpace><ElButton @click="permissionDialog.visible = false">取消</ElButton><ElButton type="primary" :loading="savingPermission" @click="savePermission">保存</ElButton></ElSpace></template>
    </ElDialog>

    <ElDialog v-model="roleDetailVisible" title="角色详情" width="640px">
      <ElDescriptions v-if="selectedRole" :column="2" border>
        <ElDescriptionsItem label="ID">{{ selectedRole.id }}</ElDescriptionsItem>
        <ElDescriptionsItem label="编码">{{ selectedRole.code }}</ElDescriptionsItem>
        <ElDescriptionsItem label="名称">{{ selectedRole.name }}</ElDescriptionsItem>
        <ElDescriptionsItem label="描述">{{ selectedRole.description || '-' }}</ElDescriptionsItem>
      </ElDescriptions>
    </ElDialog>

    <ElDialog v-model="permissionDetailVisible" title="权限详情" width="640px">
      <ElDescriptions v-if="selectedPermission" :column="2" border>
        <ElDescriptionsItem label="ID">{{ selectedPermission.id }}</ElDescriptionsItem>
        <ElDescriptionsItem label="编码">{{ selectedPermission.code }}</ElDescriptionsItem>
        <ElDescriptionsItem label="名称">{{ selectedPermission.name }}</ElDescriptionsItem>
        <ElDescriptionsItem label="描述">{{ selectedPermission.description || '-' }}</ElDescriptionsItem>
      </ElDescriptions>
    </ElDialog>

    <ElDialog v-model="rolePermissionVisible" title="配置角色权限" width="900px">
      <div v-if="selectedRole" class="role-permission-head">
        <div>
          <div class="selected-title">{{ selectedRole.name }}</div>
          <div class="selected-subtitle">{{ selectedRole.code }}</div>
        </div>
        <ElSpace>
          <ElButton @click="loadRolePermissionSelection">刷新选择</ElButton>
          <ElButton @click="selectAllPermissions">全选当前页</ElButton>
          <ElButton @click="clearSelectedPermissions">清空选择</ElButton>
          <ElButton type="primary" :loading="savingRolePermissions" @click="saveRolePermissions">保存配置</ElButton>
        </ElSpace>
      </div>

      <ElRow :gutter="16" style="margin-top: 16px;">
        <ElCol :span="12">
          <ElInput v-model="permissionDialogFilter" placeholder="筛选权限编码或名称" clearable />
        </ElCol>
        <ElCol :span="12" class="right-actions">
          <ElButton @click="bindSelectedPermissions">批量绑定</ElButton>
          <ElButton type="danger" plain @click="unbindSelectedPermissions">批量解绑</ElButton>
        </ElCol>
      </ElRow>

      <ElTransfer
        v-model="selectedPermissionIds"
        filterable
        :filter-method="transferFilterMethod"
        :data="permissionTransferData"
        :titles="['全部权限', '已分配权限']"
        :props="{ key: 'key', label: 'label' }"
        style="margin-top: 16px"
      />
    </ElDialog>
  </NuxtLayout>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { useRouter } from 'vue-router'
import { useICVApi, type PageResponse, type PermissionResponse, type RoleResponse } from '~/composables/useICVApi'

definePageMeta({ layout: 'admin' })

const router = useRouter()
const api = useICVApi()
const activeTab = ref('roles')
const loading = reactive({ roles: false, permissions: false })
const savingRole = ref(false)
const savingPermission = ref(false)
const savingRolePermissions = ref(false)
const rolePage = ref<PageResponse<RoleResponse>>({ page: 1, size: 20, total: 0, items: [] })
const permissionPage = ref<PageResponse<PermissionResponse>>({ page: 1, size: 20, total: 0, items: [] })
const allPermissions = ref<PermissionResponse[]>([])
const roleQuery = reactive({ page: 1, size: 20, keyword: '' })
const permissionQuery = reactive({ page: 1, size: 20, keyword: '' })
const roleDialog = reactive({ visible: false, id: null as number | null, form: { code: '', name: '', description: '' } })
const permissionDialog = reactive({ visible: false, id: null as number | null, form: { code: '', name: '', description: '' } })
const selectedRole = ref<RoleResponse | null>(null)
const selectedPermission = ref<PermissionResponse | null>(null)
const roleDetailVisible = ref(false)
const permissionDetailVisible = ref(false)
const rolePermissionVisible = ref(false)
const selectedPermissionIds = ref<number[]>([])
const roleFormRef = ref<FormInstance>()
const permissionFormRef = ref<FormInstance>()
const permissionDialogFilter = ref('')
const roleRules: FormRules = { code: [{ required: true, message: '请输入角色编码', trigger: 'blur' }], name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }] }
const permissionRules: FormRules = { code: [{ required: true, message: '请输入权限编码', trigger: 'blur' }], name: [{ required: true, message: '请输入权限名称', trigger: 'blur' }] }
const permissionTransferData = computed(() => allPermissions.value.map(item => ({ key: item.id, label: `${item.code} · ${item.name}`, raw: item })))

const normalize = (s: string) => s.toLowerCase()
const matchFilter = (label: string, keyword: string) => !keyword || normalize(label).includes(normalize(keyword))
const transferFilterMethod = (query: string, item: any) => matchFilter(item.label || '', query || permissionDialogFilter.value)
const highlightText = (text: string, keyword: string) => {
  if (!keyword) return text
  const escaped = keyword.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')
  return text.replace(new RegExp(`(${escaped})`, 'ig'), '<mark>$1</mark>')
}

const loadRoles = async () => { loading.roles = true; try { rolePage.value = await api.pageRoles({ page: roleQuery.page, size: roleQuery.size, keyword: roleQuery.keyword || undefined }) } catch (error: any) { ElMessage.error(error?.message || '角色列表加载失败') } finally { loading.roles = false } }
const loadPermissions = async () => { loading.permissions = true; try { permissionPage.value = await api.pagePermissions({ page: permissionQuery.page, size: permissionQuery.size, keyword: permissionQuery.keyword || undefined }); allPermissions.value = await api.listPermissions() } catch (error: any) { ElMessage.error(error?.message || '权限列表加载失败') } finally { loading.permissions = false } }
const resetRoleQuery = async () => { roleQuery.page = 1; roleQuery.keyword = ''; await loadRoles() }
const resetPermissionQuery = async () => { permissionQuery.page = 1; permissionQuery.keyword = ''; await loadPermissions() }
const reloadAll = async () => { await Promise.all([loadRoles(), loadPermissions()]) }
const openRoleDialog = (role?: RoleResponse) => { roleDialog.id = role?.id ?? null; roleDialog.form.code = role?.code ?? ''; roleDialog.form.name = role?.name ?? ''; roleDialog.form.description = role?.description ?? ''; roleDialog.visible = true }
const openPermissionDialog = (permission?: PermissionResponse) => { permissionDialog.id = permission?.id ?? null; permissionDialog.form.code = permission?.code ?? ''; permissionDialog.form.name = permission?.name ?? ''; permissionDialog.form.description = permission?.description ?? ''; permissionDialog.visible = true }
const saveRole = async () => { if (!roleFormRef.value) return; await roleFormRef.value.validate(async (valid) => { if (!valid) return; savingRole.value = true; try { if (roleDialog.id) await api.updateRole(roleDialog.id, roleDialog.form); else await api.createRole(roleDialog.form); roleDialog.visible = false; await loadRoles() } catch (error: any) { ElMessage.error(error?.message || '保存角色失败') } finally { savingRole.value = false } }) }
const savePermission = async () => { if (!permissionFormRef.value) return; await permissionFormRef.value.validate(async (valid) => { if (!valid) return; savingPermission.value = true; try { if (permissionDialog.id) await api.updatePermission(permissionDialog.id, permissionDialog.form); else await api.createPermission(permissionDialog.form); permissionDialog.visible = false; await loadPermissions() } catch (error: any) { ElMessage.error(error?.message || '保存权限失败') } finally { savingPermission.value = false } }) }
const removeRole = async (roleId: number) => { try { await api.deleteRole(roleId); ElMessage.success('角色已删除'); await loadRoles() } catch (error: any) { ElMessage.error(error?.message || '删除角色失败') } }
const removePermission = async (permissionId: number) => { try { await api.deletePermission(permissionId); ElMessage.success('权限已删除'); await loadPermissions() } catch (error: any) { ElMessage.error(error?.message || '删除权限失败') } }
const openRoleDetail = async (role: RoleResponse) => { selectedRole.value = role; selectedPermissionIds.value = (await api.listRolePermissions(role.id)).map(item => item.id); roleDetailVisible.value = true }
const openPermissionDetail = (permission: PermissionResponse) => { selectedPermission.value = permission; permissionDetailVisible.value = true }
const loadRolePermissionSelection = async () => { if (!selectedRole.value) return; const permissions = await api.listRolePermissions(selectedRole.value.id); selectedPermissionIds.value = permissions.map(item => item.id) }
const openRolePermissionDialog = async (role: RoleResponse) => { selectedRole.value = role; rolePermissionVisible.value = true; await loadRolePermissionSelection() }
const saveRolePermissions = async () => { if (!selectedRole.value) return; savingRolePermissions.value = true; try { await api.replaceRolePermissions(selectedRole.value.id, selectedPermissionIds.value); ElMessage.success('角色权限已保存') } catch (error: any) { ElMessage.error(error?.message || '保存角色权限失败') } finally { savingRolePermissions.value = false } }
const selectAllPermissions = () => { selectedPermissionIds.value = permissionTransferData.value.map(item => item.key) }
const clearSelectedPermissions = () => { selectedPermissionIds.value = [] }
const bindSelectedPermissions = async () => { if (!selectedRole.value || !selectedPermissionIds.value.length) return; await saveRolePermissions() }
const unbindSelectedPermissions = async () => { if (!selectedRole.value || !selectedPermissionIds.value.length) return; selectedPermissionIds.value = []; await saveRolePermissions() }

onMounted(reloadAll)
</script>

<style scoped>
.page-header { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; }
.page-title { font-size: 20px; font-weight: 700; color: #303133; }
.page-subtitle { margin-top: 4px; color: #909399; font-size: 13px; }
.toolbar { margin-bottom: 12px; }
.pagination-wrap { margin-top: 16px; display: flex; justify-content: flex-end; }
.role-main-cell { display: flex; flex-direction: column; gap: 4px; }
.role-name { font-size: 14px; font-weight: 600; color: #303133; line-height: 1.4; }
.role-code { font-size: 12px; color: #909399; line-height: 1.4; word-break: break-all; }
.tree-card { min-height: 320px; }
.selected-title { font-size: 16px; font-weight: 700; }
.selected-subtitle { margin-top: 2px; font-size: 12px; color: #909399; }
.role-permission-head { display: flex; justify-content: space-between; align-items: center; gap: 12px; }
.section-title { margin: 16px 0 8px; font-weight: 700; }
.right-actions { display: flex; justify-content: flex-end; }
</style>
