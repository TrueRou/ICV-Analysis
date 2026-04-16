<template>
  <div class="admin-layout">
    <aside class="admin-sidebar">
      <div class="admin-header">
        <h1 class="admin-title">ICV 管理后台</h1>
        <NuxtLink to="/" class="back-link">← 返回首页</NuxtLink>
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
          <el-menu-item index="/admin/lidar/import">数据导入</el-menu-item>
          <el-menu-item index="/admin/lidar/list">数据列表</el-menu-item>
          <el-menu-item index="/admin/lidar/frames">雷达帧分析</el-menu-item>
          <el-menu-item index="/admin/lidar/points">雷达点分析</el-menu-item>
        </el-sub-menu>

        <el-sub-menu index="gnss">
          <template #title>
            <span>GNSS</span>
          </template>
          <el-menu-item index="/admin/gnss/import">数据导入</el-menu-item>
          <el-menu-item index="/admin/gnss/list">数据列表</el-menu-item>
        </el-sub-menu>

        <el-sub-menu index="mmwave">
          <template #title>
            <span>毫米波雷达</span>
          </template>
          <el-menu-item index="/admin/mmwave/import">数据导入</el-menu-item>
          <el-menu-item index="/admin/mmwave/list">数据列表</el-menu-item>
          <el-menu-item index="/admin/mmwave/frames">目标对象</el-menu-item>
        </el-sub-menu>

        <el-sub-menu index="video">
          <template #title>
            <span>视频</span>
          </template>
          <el-menu-item index="/admin/video/import">视频上传</el-menu-item>
        </el-sub-menu>

        <el-menu-item index="/admin/export">
          <span>数据导出</span>
        </el-menu-item>
      </el-menu>
    </aside>

    <main class="admin-content">
      <slot />
    </main>
  </div>
</template>

<script setup lang="ts">
const route = useRoute()
const router = useRouter()

const activeMenu = computed(() => route.path)

const handleMenuSelect = (index: string) => {
  router.push(index)
}
</script>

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
  margin: 0 0 12px 0;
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
