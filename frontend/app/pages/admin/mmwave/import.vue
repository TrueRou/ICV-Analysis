<script setup lang="ts">
import type { UploadInstance, UploadProps } from 'element-plus'
import type { MillimeterWaveLidarImportResponse } from '~/composables/useICVApi'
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
    return auth.hasPermission('mmwave:import')
})

const loading = ref(false)
const selectedFile = ref<File | null>(null)
const result = ref<MillimeterWaveLidarImportResponse | null>(null)

const form = reactive({
    sensorId: 0,
    samplingRatio: 1,
})

const handleFileChange: UploadProps['onChange'] = (uploadFile) => {
    selectedFile.value = uploadFile.raw || null
}

const handleFileRemove: UploadProps['onRemove'] = () => {
    selectedFile.value = null
}

async function submit() {
    if (!canImport.value) {
        ElMessage.warning('当前账号没有毫米波导入权限')
        return
    }

    if (!selectedFile.value) {
        ElMessage.warning('请先选择要导入的文件')
        return
    }

    loading.value = true
    try {
        result.value = await api.importMillimeterWaveFile(selectedFile.value, form.sensorId, form.samplingRatio)
        ElMessage.success('毫米波数据导入成功')
    }
    catch (error: any) {
        ElMessage.error(error?.message || '导入失败')
    }
    finally {
        loading.value = false
    }
}

function resetForm() {
    form.sensorId = 0
    form.samplingRatio = 1
    selectedFile.value = null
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
                            毫米波数据导入
                        </div>
                        <ElButton text @click="router.push('/admin/mmwave/list')">
                            数据列表
                        </ElButton>
                    </div>
                </template>

                <ElForm label-width="120px" class="import-form">
                    <ElFormItem label="传感器 ID">
                        <ElInputNumber v-model="form.sensorId" :min="0" :controls="true" />
                    </ElFormItem>

                    <ElFormItem label="采样比例">
                        <ElInputNumber v-model="form.samplingRatio" :min="1" :controls="true" />
                    </ElFormItem>

                    <ElFormItem label="数据文件">
                        <ElUpload
                            ref="uploadRef"
                            drag
                            :auto-upload="false"
                            :limit="1"
                            :on-change="handleFileChange"
                            :on-remove="handleFileRemove"
                            accept=".bin,.log,.txt"
                        >
                            <ElIcon class="el-icon--upload">
                                <UploadFilled />
                            </ElIcon>
                            <div class="el-upload__text">
                                拖拽文件到此处，或<em>点击上传</em>
                            </div>
                            <template #tip>
                                <div class="el-upload__tip">
                                    支持 .bin / .log / .txt
                                </div>
                            </template>
                        </ElUpload>
                    </ElFormItem>

                    <ElFormItem>
                        <ElSpace>
                            <ElButton type="primary" :disabled="!canImport" :loading="loading" @click="submit">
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
                    <ElDescriptionsItem label="文件名">
                        {{ result?.fileName ?? '-' }}
                    </ElDescriptionsItem>
                    <ElDescriptionsItem label="总帧数">
                        {{ result?.totalFrames ?? '-' }}
                    </ElDescriptionsItem>
                    <ElDescriptionsItem label="入库目标数">
                        {{ result?.objectsStored ?? '-' }}
                    </ElDescriptionsItem>
                    <ElDescriptionsItem label="文件目标总数（估算）">
                        {{ result?.totalObjectsInFile ?? '-' }}
                    </ElDescriptionsItem>
                    <ElDescriptionsItem label="建议采样比例">
                        {{ result?.recommendedSamplingRatio ?? '-' }}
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
