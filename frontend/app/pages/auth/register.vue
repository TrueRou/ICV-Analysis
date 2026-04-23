<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { reactive, ref } from 'vue'

const route = useRoute()
const auth = useAuth()

const submitting = ref(false)
const form = reactive({
    username: '',
    email: '',
    password: '',
    confirmPassword: '',
})

const emailReg = /^[^\s@]+@[^\s@][^\s.@]*\.[^\s@]+$/
const passwordReg = /^(?=.*[A-Z])(?=.*\d)[A-Z\d]{8,}$/i

async function handleRegister() {
    if (!form.username.trim()) {
        ElMessage.warning('请输入用户名')
        return
    }

    if (!emailReg.test(form.email.trim())) {
        ElMessage.warning('请输入正确的邮箱地址')
        return
    }

    if (!passwordReg.test(form.password)) {
        ElMessage.warning('密码至少8位，且必须包含字母和数字')
        return
    }

    if (form.password !== form.confirmPassword) {
        ElMessage.warning('两次输入的密码不一致')
        return
    }

    submitting.value = true
    const username = form.username.trim()
    const email = form.email.trim()
    try {
        await auth.register({ username, email, password: form.password })
        ElMessage.success('注册成功，已自动登录')

        const redirect = typeof route.query.redirect === 'string' && route.query.redirect
            ? route.query.redirect
            : '/admin'
        await navigateTo(redirect)
    }
    catch (error: any) {
        ElMessage.error(error?.message || '注册失败，请检查输入信息')
    }
    finally {
        submitting.value = false
    }
}

async function goLogin() {
    const redirect = typeof route.query.redirect === 'string' && route.query.redirect
        ? route.query.redirect
        : '/admin'
    await navigateTo(`/auth/login?redirect=${encodeURIComponent(redirect)}`)
}

async function goHome() {
    await navigateTo('/')
}
</script>

<template>
    <div class="register-page">
        <ElCard class="register-card" shadow="hover">
            <template #header>
                <div class="card-title">
                    ICV 用户注册
                </div>
            </template>

            <ElForm label-position="top" @submit.prevent="handleRegister">
                <ElFormItem label="用户名">
                    <ElInput v-model="form.username" placeholder="请输入用户名" autocomplete="username" />
                </ElFormItem>

                <ElFormItem label="邮箱">
                    <ElInput v-model="form.email" placeholder="请输入邮箱" autocomplete="email" />
                </ElFormItem>

                <ElFormItem label="密码">
                    <ElInput
                        v-model="form.password"
                        type="password"
                        show-password
                        placeholder="至少8位，包含字母和数字"
                        autocomplete="new-password"
                    />
                </ElFormItem>

                <ElFormItem label="确认密码">
                    <ElInput
                        v-model="form.confirmPassword"
                        type="password"
                        show-password
                        placeholder="请再次输入密码"
                        autocomplete="new-password"
                        @keyup.enter="handleRegister"
                    />
                </ElFormItem>

                <ElFormItem>
                    <ElSpace fill style="width: 100%">
                        <ElButton type="primary" :loading="submitting" @click="handleRegister">
                            注册并登录
                        </ElButton>
                        <ElButton @click="goLogin">
                            返回登录
                        </ElButton>
                        <ElButton @click="goHome">
                            返回首页
                        </ElButton>
                    </ElSpace>
                </ElFormItem>
            </ElForm>
        </ElCard>
    </div>
</template>

<style scoped>
.register-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #eef4ff 0%, #f8fbff 100%);
  padding: 16px;
}

.register-card {
  width: 100%;
  max-width: 480px;
}

.card-title {
  font-size: 18px;
  font-weight: 700;
  color: #303133;
}
</style>
