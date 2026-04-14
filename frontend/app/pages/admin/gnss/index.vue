<template>
  <ElCard shadow="never">
    <template #header><div class="card-title">GNSS 接口概览</div></template>
    <ElAlert
      title="当前后端源码中未发现 GNSS Controller，以下页面已按约定接口预留。"
      type="warning"
      :closable="false"
      show-icon
    />

    <ElTable class="mt16" :data="interfaces" style="width: 100%">
      <ElTableColumn prop="method" label="Method" width="100" />
      <ElTableColumn prop="path" label="Path" min-width="260" />
      <ElTableColumn prop="desc" label="说明" min-width="180" />
    </ElTable>
  </ElCard>
</template>

<script setup lang="ts">
definePageMeta({
  layout: 'admin'
})

const interfaces = [
  { method: 'POST', path: '/api/gnss/upload', desc: '上传 GNSS 文件' },
  { method: 'GET', path: '/api/gnss/data', desc: '分页查询 GNSS 数据' },
  { method: 'GET', path: '/api/gnss/data/{id}', desc: 'GNSS 单条详情' },
  { method: 'GET', path: '/api/gnss/data/range', desc: '时间范围查询' },
  { method: 'DELETE', path: '/api/gnss/data', desc: '清空 GNSS 数据' }
]
</script>

<style scoped>
.card-title {
  font-weight: 700;
}

.mt16 {
  margin-top: 16px;
}
</style>
