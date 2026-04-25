<script setup lang="ts">
const route = useRoute()
const auth = useAuth()

const submitting = ref(false)
const form = reactive({
    username: '',
    password: '',
})

async function handleLogin() {
    if (!form.username.trim() || !form.password) {
        ElMessage.warning('请输入用户名和密码')
        return
    }

    submitting.value = true
    try {
        await auth.login(form.username.trim(), form.password)
        ElMessage.success('登录成功')

        const redirect = typeof route.query.redirect === 'string' && route.query.redirect
            ? route.query.redirect
            : '/'
        await navigateTo(redirect)
    }
    catch (error: any) {
        ElMessage.error(error?.message || '登录失败，请检查用户名和密码')
    }
    finally {
        submitting.value = false
    }
}

async function goRegister() {
    const redirect = typeof route.query.redirect === 'string' && route.query.redirect
        ? route.query.redirect
        : '/admin'
    await navigateTo(`/auth/register?redirect=${encodeURIComponent(redirect)}`)
}
</script>

<template>
    <div class="login-page">
        <ElCard class="login-card" shadow="hover">
            <template #header>
                <div class="card-title">
                    ICV 用户登录
                </div>
            </template>

            <div style="margin-bottom: 16px; color: #606266;">
                默认管理账号：<code>admin</code>，密码：<code>admin123456</code>
            </div>

            <div style="margin-bottom: 16px; color: #606266;">
                默认学生账号：<code>student</code>，密码：<code>student123456</code>
            </div>

            <ElForm label-position="top" @submit.prevent="handleLogin">
                <ElFormItem label="用户名">
                    <ElInput v-model="form.username" placeholder="请输入用户名" autocomplete="username" />
                </ElFormItem>

                <ElFormItem label="密码">
                    <ElInput
                        v-model="form.password"
                        type="password"
                        show-password
                        placeholder="请输入密码"
                        autocomplete="current-password"
                        @keyup.enter="handleLogin"
                    />
                </ElFormItem>

                <ElFormItem>
                    <ElSpace fill style="width: 100%">
                        <ElButton type="primary" :loading="submitting" @click="handleLogin">
                            登录
                        </ElButton>
                        <ElButton @click="goRegister">
                            去注册
                        </ElButton>
                    </ElSpace>
                </ElFormItem>
            </ElForm>
        </ElCard>
    </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #eef4ff 0%, #f8fbff 100%);
  padding: 16px;
}

.login-card {
  width: 100%;
  max-width: 420px;
}

.card-title {
  font-size: 18px;
  font-weight: 700;
  color: #303133;
}
</style>
