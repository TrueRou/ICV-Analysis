<script setup lang="ts">
import { ElMessage } from 'element-plus'

const route = useRoute()
const router = useRouter()
const auth = useAuth()

const activeMenu = computed(() => route.path)
const currentUser = computed(() => auth.user.value)

function can(permissionCode: string) {
    if (!auth.access.value)
        return true
    return auth.hasPermission(permissionCode)
}

async function handleLogout() {
    auth.logout()
    ElMessage.success('已退出登录')
    await navigateTo('/auth/login')
}

onMounted(async () => {
    auth.ensureHydrated()
    if (!auth.user.value && auth.isAuthenticated.value) {
        try {
            await auth.loadProfile()
        }
        catch {
            auth.clearAuth()
            await navigateTo('/auth/login')
        }
    }
})

function handleMenuSelect(index: string) {
    router.push(index)
}
</script>

<template>
    <div class="admin-layout">
        <aside class="admin-sidebar">
            <div class="admin-header">
                <h1 class="admin-title">
                    ICV 管理后台
                </h1>
                <div class="header-actions">
                    <div class="header-links">
                        <NuxtLink to="/" class="back-link">
                            ← 返回首页
                        </NuxtLink>
                    </div>
                </div>
            </div>

            <el-menu
                :default-active="activeMenu"
                class="admin-menu"
                @select="handleMenuSelect"
            >
                <el-menu-item index="/admin">
                    <span>仪表盘</span>
                </el-menu-item>

                <el-sub-menu index="lidar">
                    <template #title>
                        <span>激光雷达</span>
                    </template>
                    <el-menu-item v-if="can('laser:import')" index="/admin/lidar/import">
                        数据导入
                    </el-menu-item>
                    <el-menu-item index="/admin/lidar/list">
                        数据列表
                    </el-menu-item>
                    <el-menu-item index="/admin/lidar/frames">
                        雷达帧分析
                    </el-menu-item>
                    <el-menu-item index="/admin/lidar/points">
                        雷达点分析
                    </el-menu-item>
                </el-sub-menu>

                <el-sub-menu index="gnss">
                    <template #title>
                        <span>GNSS</span>
                    </template>
                    <el-menu-item v-if="can('gnss:import')" index="/admin/gnss/import">
                        数据导入
                    </el-menu-item>
                    <el-menu-item index="/admin/gnss/list">
                        数据列表
                    </el-menu-item>
                </el-sub-menu>

                <el-sub-menu index="mmwave">
                    <template #title>
                        <span>毫米波雷达</span>
                    </template>
                    <el-menu-item v-if="can('mmwave:import')" index="/admin/mmwave/import">
                        数据导入
                    </el-menu-item>
                    <el-menu-item index="/admin/mmwave/list">
                        数据列表
                    </el-menu-item>
                    <el-menu-item index="/admin/mmwave/frames">
                        目标对象
                    </el-menu-item>
                </el-sub-menu>

                <el-sub-menu index="video">
                    <template #title>
                        <span>视频处理</span>
                    </template>
                    <el-menu-item index="/admin/video/import">
                        视频上传
                    </el-menu-item>
                    <el-menu-item index="/admin/video/tasks">
                        任务列表
                    </el-menu-item>
                </el-sub-menu>

                <el-sub-menu v-if="can('role:manage')" index="system">
                    <template #title>
                        <span>系统管理</span>
                    </template>
                    <el-menu-item v-if="can('export:create')" index="/admin/export">
                        导出管理
                    </el-menu-item>
                    <el-menu-item index="/admin/system/users">
                        用户管理
                    </el-menu-item>
                    <el-menu-item index="/admin/system/roles">
                        角色管理
                    </el-menu-item>
                    <el-menu-item index="/admin/system/permissions">
                        权限管理
                    </el-menu-item>
                    <el-menu-item index="/admin/system/audit">
                        审计日志
                    </el-menu-item>
                </el-sub-menu>
            </el-menu>

            <div class="admin-footer">
                <div v-if="currentUser" class="user-card">
                    <div class="user-avatar">
                        {{ currentUser.username.slice(0, 1).toUpperCase() }}
                    </div>
                    <div class="user-meta">
                        <div class="user-label">
                            当前用户
                        </div>
                        <div class="user-name">
                            {{ currentUser.username }}
                        </div>
                    </div>
                </div>
                <div class="footer-actions">
                    <el-button type="danger" plain @click="handleLogout">
                        退出登录
                    </el-button>
                </div>
            </div>
        </aside>

        <main class="admin-content">
            <slot />
        </main>
    </div>
</template>

<style scoped>
.admin-layout {
  display: grid;
  grid-template-columns: 240px minmax(0, 1fr);
  width: 100%;
  min-height: 100vh;
  background: #f5f7fa;
}

.admin-sidebar {
  display: flex;
  flex-direction: column;
  background: #fff;
  border-right: 1px solid #dcdfe6;
}

.admin-header {
  padding: 24px 20px;
  border-bottom: 1px solid #dcdfe6;
}

.admin-title {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
  color: #303133;
}

.back-link {
  font-size: 14px;
  color: #909399;
  text-decoration: none;
  transition: color 0.2s;
}

.back-link:hover {
  color: #409eff;
}

.admin-menu {
  flex: 1;
  border-right: none;
}

.admin-footer {
  padding: 14px 12px 16px;
  border-top: 1px solid #ebeef5;
  background: linear-gradient(180deg, #fff 0%, #f8faff 100%);
}

.user-card {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px;
  border: 1px solid #e7eefb;
  border-radius: 10px;
  background: #fff;
  margin-bottom: 10px;
}

.user-avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #409eff;
  color: #fff;
  font-size: 14px;
  font-weight: 700;
}

.user-meta {
  min-width: 0;
}

.user-label {
  font-size: 12px;
  color: #909399;
}

.user-name {
  font-size: 14px;
  color: #303133;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.footer-actions {
  display: grid;
  grid-template-columns: 1fr;
  gap: 8px;
}

.admin-content {
  padding: 24px;
  overflow-y: auto;
}

@media (max-width: 960px) {
  .admin-layout {
    grid-template-columns: 1fr;
    grid-template-rows: auto minmax(0, 1fr);
  }

  .admin-sidebar {
    border-right: none;
    border-bottom: 1px solid #dcdfe6;
  }
}
</style>
