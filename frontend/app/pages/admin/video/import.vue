<script setup lang="ts">
import type { UploadInstance, UploadProps } from 'element-plus'
import { UploadFilled } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useICVApi } from '~/composables/useICVApi'

definePageMeta({
    layout: 'admin',
})

const api = useICVApi()
const router = useRouter()
const uploadRef = ref<UploadInstance>()

const submitting = ref(false)
const selectedFiles = ref<File[]>([])

const form = reactive({
    quality: 70,
    frameInterval: 1,
})

const handleFileChange: UploadProps['onChange'] = (uploadFile) => {
    if (uploadFile.raw) {
        selectedFiles.value.push(uploadFile.raw)
    }
}

const handleFileRemove: UploadProps['onRemove'] = (uploadFile) => {
    const raw = uploadFile.raw
    if (raw) {
        selectedFiles.value = selectedFiles.value.filter(f => f !== raw)
    }
}

async function submit() {
    if (selectedFiles.value.length === 0) {
        ElMessage.warning('请先选择视频文件')
        return
    }

    submitting.value = true
    try {
        const records = await api.batchCreateVideoProcess(selectedFiles.value, {
            quality: form.quality,
            frameInterval: form.frameInterval,
        })
        ElMessage.success(`已创建 ${records.length} 个视频处理任务`)
        await router.push('/admin/video/tasks')
    }
    catch (error: any) {
        ElMessage.error(error?.message || '创建视频处理任务失败')
    }
    finally {
        submitting.value = false
    }
}

function resetForm() {
    selectedFiles.value = []
    form.quality = 70
    form.frameInterval = 1
    uploadRef.value?.clearFiles()
}
</script>

<template>
    <ElCard shadow="never" class="mb16">
        <template #header>
            <div class="card-header">
                <div class="card-title">
                    视频上传
                </div>
                <ElButton text @click="router.push('/admin/video/tasks')">
                    前往任务列表
                </ElButton>
            </div>
        </template>

        <ElForm label-width="180px" class="import-form">
            <ElFormItem label="视频文件（支持批量）">
                <ElUpload
                    ref="uploadRef" drag :auto-upload="false" multiple accept="video/*,.mp4,.mov,.avi,.mkv"
                    :on-change="handleFileChange" :on-remove="handleFileRemove"
                >
                    <ElIcon class="el-icon--upload">
                        <UploadFilled />
                    </ElIcon>
                    <div class="el-upload__text">
                        拖拽视频到此处，或<em>点击上传</em>（支持多选）
                    </div>
                </ElUpload>
                <div v-if="selectedFiles.length > 0" class="field-tip">
                    已选择 {{ selectedFiles.length }} 个文件
                </div>
            </ElFormItem>

            <ElFormItem label="JPEG 压缩质量">
                <ElInputNumber v-model="form.quality" :min="1" :max="100" :step="1" />
            </ElFormItem>

            <ElFormItem label="抽帧间隔">
                <ElInputNumber v-model="form.frameInterval" :min="1" :step="1" />
            </ElFormItem>

            <ElFormItem>
                <ElSpace>
                    <ElButton type="primary" :loading="submitting" @click="submit">
                        开始处理
                    </ElButton>
                    <ElButton @click="resetForm">
                        重置
                    </ElButton>
                </ElSpace>
            </ElFormItem>
        </ElForm>
    </ElCard>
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

.field-tip {
  margin-left: 10px;
  color: #909399;
  font-size: 12px;
}

.w-full {
  width: 100%;
}

.mb16 {
  margin-bottom: 16px;
}
</style>
