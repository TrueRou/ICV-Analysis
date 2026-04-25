<script setup lang="ts">
defineProps<{ realtimeActive?: boolean }>()
const emit = defineEmits<{ 'toggle-realtime': [] }>()

const auth = useAuth()
const router = useRouter()

const username = computed(() => auth.user.value?.username ?? '')
const initial = computed(() => username.value.slice(0, 1).toUpperCase() || '?')

function goAdmin() {
    router.push('/admin')
}

function handleLogout() {
    auth.logout()
    navigateTo('/auth/login')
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
</script>

<template>
    <div class="user-bar">
        <div class="user-bar__info">
            <span class="user-bar__avatar">{{ initial }}</span>
            <span class="user-bar__name">{{ username }}</span>
        </div>
        <div class="user-bar__actions">
            <button
                class="user-bar__btn"
                :class="{ 'user-bar__btn--active': realtimeActive }"
                title="实时地图"
                @click="emit('toggle-realtime')"
            >
                <svg xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M2 12h2"/><path d="M6.8 6.8l1.4 1.4"/><path d="M12 2v2"/><path d="M17.2 6.8l-1.4 1.4"/><path d="M22 12h-2"/><path d="M17.2 17.2l-1.4-1.4"/><path d="M12 22v-2"/><path d="M6.8 17.2l1.4-1.4"/><circle cx="12" cy="12" r="4"/><circle cx="12" cy="12" r="1"/></svg>
            </button>
            <button class="user-bar__btn" title="管理面板" @click="goAdmin">
                <svg xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z"/><circle cx="12" cy="12" r="3"/></svg>
            </button>
            <button class="user-bar__btn user-bar__btn--danger" title="退出登录" @click="handleLogout">
                <svg xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/></svg>
            </button>
        </div>
    </div>
</template>

<style scoped>
.user-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 10px;
  border-radius: 14px;
  border: 1px solid rgba(148, 163, 184, 0.18);
  background: #fdfcf7;
  flex-shrink: 0;
}

.user-bar__info {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.user-bar__avatar {
  width: 30px;
  height: 30px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #409eff;
  color: #fff;
  font-size: 13px;
  font-weight: 700;
  flex-shrink: 0;
}

.user-bar__name {
  font-size: 13px;
  font-weight: 600;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-bar__actions {
  display: flex;
  gap: 4px;
  flex-shrink: 0;
}

.user-bar__btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: #6b7280;
  cursor: pointer;
  transition: background 0.15s, color 0.15s;
}

.user-bar__btn:hover {
  background: rgba(0, 0, 0, 0.06);
  color: #374151;
}

.user-bar__btn--danger:hover {
  background: rgba(239, 68, 68, 0.1);
  color: #ef4444;
}

.user-bar__btn--active {
  background: rgba(64, 158, 255, 0.15);
  color: #409eff;
}
</style>
