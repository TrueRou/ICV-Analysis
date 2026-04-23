<script setup lang="ts">
import type { UploadInstance, UploadProps } from 'element-plus'
import type { LaserLidarImportResponse } from '~/composables/useICVApi'
import { UploadFilled } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useICVApi } from '~/composables/useICVApi'

definePageMeta({
    layout: 'admin',
})

const api = useICVApi()
const router = useRouter()
const uploadRef = ref<UploadInstance>()
const auth = useAuth()

const canImport = computed(() => {
    if (!auth.access.value)
        return true
    return auth.hasPermission('laser:import')
})

const loading = ref(false)
const file = ref<File | null>(null)
const result = ref<LaserLidarImportResponse | null>(null)

const form = reactive({
    downsampleRatio: 1,
})

const handleFileChange: UploadProps['onChange'] = (uploadFile) => {
    file.value = uploadFile?.raw || null
}

const handleFileRemove: UploadProps['onRemove'] = () => {
    file.value = null
}

async function submitImport() {
    if (!canImport.value) {
        ElMessage.warning('当前账号没有激光雷达导入权限')
        return
    }

    if (!file.value) {
        ElMessage.warning('请先选择文件')
        return
    }

    loading.value = true
    try {
        result.value = await api.importLidarPcap(
            file.value,
            form.downsampleRatio > 1 ? form.downsampleRatio : undefined,
        )
        ElMessage.success('数据导入成功')
    }
    catch (error: any) {
        ElMessage.error(error?.message || '激光雷达数据导入失败')
    }
    finally {
        loading.value = false
    }
}

function resetForm() {
    form.downsampleRatio = 1
    file.value = null
    result.value = null
    uploadRef.value?.clearFiles()
}
</script>

<template>
    <ElRow :gutter="16" class="import-page">
        <ElCol :xs="24" :md="12">
            <ElCard shadow="never" class="mb16">
                <template #header>
                    <div class="card-header">
                        <div class="card-title">
                            激光雷达数据导入
                        </div>
                        <ElButton text @click="router.push('/admin/lidar/list')">
                            数据列表
                        </ElButton>
                    </div>
                </template>

                <ElForm label-width="120px" class="import-form">
                    <ElFormItem label="抽稀比例">
                        <ElInputNumber v-model="form.downsampleRatio" :min="1" />
                    </ElFormItem>
                    <ElFormItem label="数据文件">
                        <ElUpload
                            ref="uploadRef"
                            drag
                            :auto-upload="false"
                            :limit="1"
                            :on-change="handleFileChange"
                            :on-remove="handleFileRemove"
                        >
                            <ElIcon class="el-icon--upload">
                                <UploadFilled />
                            </ElIcon>
                            <div class="el-upload__text">
                                拖拽文件到此处，或<em>点击上传</em>
                            </div>
                        </ElUpload>
                    </ElFormItem>
                    <ElFormItem>
                        <ElSpace>
                            <ElButton type="primary" :disabled="!canImport" :loading="loading" @click="submitImport">
                                开始导入
                            </ElButton>
                            <ElButton @click="resetForm">
                                重置
                            </ElButton>
                        </ElSpace>
                    </ElFormItem>
                </ElForm>
            </ElCard>
        </ElCol>

        <ElCol :xs="24" :md="12">
            <ElCard shadow="never" class="mb16">
                <template #header>
                    <div class="card-title">
                        导入结果
                    </div>
                </template>
                <ElDescriptions :column="1" border>
                    <ElDescriptionsItem label="Scan ID">
                        {{ result?.scanId ?? '-' }}
                    </ElDescriptionsItem>
                    <ElDescriptionsItem label="采集文件">
                        {{ result?.captureFile ?? '-' }}
                    </ElDescriptionsItem>
                    <ElDescriptionsItem label="导入帧数">
                        {{ result?.importedFrames ?? '-' }}
                    </ElDescriptionsItem>
                    <ElDescriptionsItem label="导入点数">
                        {{ result?.importedPoints ?? '-' }}
                    </ElDescriptionsItem>
                    <ElDescriptionsItem label="抽稀比例">
                        {{ result?.downsampleRatio ?? '-' }}
                    </ElDescriptionsItem>
                </ElDescriptions>
            </ElCard>
        </ElCol>
    </ElRow>
</template>

<style scoped>
.card-title {
  font-weight: 700;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.import-form {
  max-width: 720px;
}

.mb16 {
  margin-bottom: 16px;
}
</style>
