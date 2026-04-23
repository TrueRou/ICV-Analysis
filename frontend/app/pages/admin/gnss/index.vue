<script setup lang="ts">
definePageMeta({
    layout: 'admin',
})

const interfaces = [
    { method: 'POST', path: '/api/gnss/upload', desc: '数据导入（上传 GNSS 文件）' },
    { method: 'GET', path: '/api/gnss/data', desc: '分页查询 GNSS 数据' },
    { method: 'GET', path: '/api/gnss/data/{id}', desc: 'GNSS 单条详情' },
    { method: 'GET', path: '/api/gnss/data/range', desc: '时间范围查询' },
    { method: 'DELETE', path: '/api/gnss/data', desc: '清空 GNSS 数据' },
]
</script>

<template>
    <ElCard shadow="never">
        <template #header>
            <div class="card-title">
                GNSS 接口概览
            </div>
        </template>
        <ElAlert
            title="GNSS 接口已可用，以下为当前数据导入与查询相关接口。"
            type="success"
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

<style scoped>
.card-title {
  font-weight: 700;
}

.mt16 {
  margin-top: 16px;
}
</style>
