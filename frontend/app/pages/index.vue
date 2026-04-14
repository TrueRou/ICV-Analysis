<template>
  <div class="page-shell">
    <aside class="sidebar-placeholder">
      <div class="sidebar-card">
        <p class="sidebar-card__eyebrow">Menu</p>
        <h1 class="sidebar-card__title">ICV Analysis</h1>
        <p class="sidebar-card__text">
          左侧区域已预留，可用于后续放置菜单、筛选项或控制面板。
        </p>
        <NuxtLink to="/admin" class="admin-link">
          进入管理后台 →
        </NuxtLink>
      </div>
    </aside>

    <main class="map-panel">
      <AmapMap />
    </main>
  </div>
</template>

<style scoped>
.page-shell {
  display: grid;
  grid-template-columns: 320px minmax(0, 1fr);
  width: 100%;
  min-height: 100vh;
  background: #f5f7fa;
}

.sidebar-placeholder {
  position: relative;
  z-index: 1;
  display: flex;
  padding: 24px;
  background: rgba(255, 255, 255, 0.92);
  border-right: 1px solid #dcdfe6;
  backdrop-filter: blur(10px);
}

.sidebar-card {
  display: flex;
  flex-direction: column;
  gap: 12px;
  align-self: flex-start;
}

.sidebar-card__eyebrow {
  margin: 0;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  color: #909399;
}

.sidebar-card__title {
  margin: 0;
  font-size: 28px;
  line-height: 1.2;
  color: #303133;
}

.sidebar-card__text {
  margin: 0;
  font-size: 14px;
  line-height: 1.6;
  color: #606266;
}

.admin-link {
  margin-top: 8px;
  padding: 10px 16px;
  font-size: 14px;
  font-weight: 500;
  color: #409eff;
  text-decoration: none;
  background: #ecf5ff;
  border-radius: 4px;
  transition: all 0.2s;
}

.admin-link:hover {
  background: #409eff;
  color: #fff;
}

.map-panel {
  min-width: 0;
  min-height: 100vh;
}

@media (max-width: 960px) {
  .page-shell {
    grid-template-columns: 1fr;
    grid-template-rows: auto minmax(0, 1fr);
  }

  .sidebar-placeholder {
    border-right: 0;
    border-bottom: 1px solid #dcdfe6;
  }
}
</style>
