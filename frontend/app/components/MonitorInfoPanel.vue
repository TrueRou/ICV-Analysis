<script setup lang="ts">
import type { TrackPoint } from '../types/monitor'
import type { UserAccessInfo, UserInfo } from '../types/api'

defineProps<{
  currentPoint: TrackPoint | null
  highlightedEvents: Array<{
    id: string
    title: string
    detail: string
    status: string
  }>
  username: string
  password: string
  authLoading: boolean
  authError: string
  currentUser: UserInfo | null
  currentAccess: UserAccessInfo | null
  backendConnected: boolean
  loading: boolean
  errorMessage: string
  sourceSummary: Array<{
    label: string
    value: string
  }>
}>()

const emit = defineEmits<{
  selectEvent: [eventId: string]
  updateUsername: [value: string]
  updatePassword: [value: string]
  login: []
  logout: []
  refreshGnss: []
}>()
</script>

<template>
  <aside class="panel stack">
    <article class="info-card">
      <div class="section-head">
        <h2>账号联调</h2>
        <span class="badge" :class="{ 'badge--danger': !backendConnected }">
          {{ backendConnected ? '后端已连通' : '等待后端' }}
        </span>
      </div>

      <template v-if="currentUser">
        <div class="user-card">
          <strong>{{ currentUser.username }}</strong>
          <p>{{ currentUser.email }}</p>
          <small>ID: {{ currentUser.id }}</small>
        </div>

        <div v-if="currentAccess" class="access-card">
          <p>角色：{{ currentAccess.roles.map(role => role.name).join('、') || '未分配' }}</p>
          <p>权限数：{{ currentAccess.permissions.length }}</p>
        </div>

        <div class="button-row">
          <button type="button" class="action-button" @click="emit('refreshGnss')">刷新轨迹</button>
          <button type="button" class="action-button action-button--ghost" @click="emit('logout')">退出登录</button>
        </div>
      </template>

      <template v-else>
        <label class="field">
          <span>用户名</span>
          <input
            :value="username"
            type="text"
            placeholder="请输入用户名"
            @input="emit('updateUsername', ($event.target as HTMLInputElement).value)"
          >
        </label>

        <label class="field">
          <span>密码</span>
          <input
            :value="password"
            type="password"
            placeholder="请输入密码"
            @input="emit('updatePassword', ($event.target as HTMLInputElement).value)"
          >
        </label>

        <button type="button" class="action-button" :disabled="authLoading" @click="emit('login')">
          {{ authLoading ? '登录中...' : '登录并获取用户信息' }}
        </button>
        <p v-if="authError" class="message message--error">{{ authError }}</p>
      </template>

      <p v-if="loading" class="message">GNSS 数据加载中...</p>
      <p v-else-if="errorMessage" class="message message--error">{{ errorMessage }}</p>
    </article>

    <article class="info-card">
      <div class="section-head">
        <h2>车辆状态</h2>
        <span class="badge">{{ currentPoint?.status || '待机' }}</span>
      </div>
      <dl v-if="currentPoint" class="detail-list">
        <div>
          <dt>车速</dt>
          <dd>{{ currentPoint.speed }} km/h</dd>
        </div>
        <div>
          <dt>GNSS</dt>
          <dd>{{ currentPoint.gnssQuality }}</dd>
        </div>
        <div>
          <dt>航向角</dt>
          <dd>{{ currentPoint.heading }}°</dd>
        </div>
        <div>
          <dt>道路</dt>
          <dd>{{ currentPoint.roadName }}</dd>
        </div>
      </dl>
    </article>

    <article class="info-card">
      <div class="section-head">
        <h2>关键事件</h2>
        <span class="section-head__sub">答辩演示可用</span>
      </div>
      <button
        v-for="event in highlightedEvents"
        :key="event.id"
        class="event-row"
        type="button"
        @click="emit('selectEvent', event.id)"
      >
        <strong>{{ event.title }}</strong>
        <span>{{ event.detail }}</span>
        <small>{{ event.status }}</small>
      </button>
    </article>

    <article class="info-card">
      <div class="section-head">
        <h2>数据源状态</h2>
        <span class="section-head__sub">真实接口</span>
      </div>
      <div class="source-list">
        <div v-for="item in sourceSummary" :key="item.label" class="source-item">
          <span>{{ item.label }}</span>
          <span>{{ item.value }}</span>
        </div>
      </div>
    </article>
  </aside>
</template>

<style scoped>
.panel {
  padding: 18px;
  border-radius: 28px;
  backdrop-filter: blur(16px);
  background: rgba(255, 255, 255, 0.82);
  border: 1px solid rgba(148, 163, 184, 0.22);
  box-shadow: 0 20px 45px rgba(15, 23, 42, 0.08);
}

.stack {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.info-card {
  padding: 18px;
  border-radius: 22px;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.98), rgba(248, 250, 252, 0.92));
  border: 1px solid rgba(148, 163, 184, 0.12);
}

.section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.section-head h2 {
  margin: 0;
  font-size: 18px;
}

.section-head__sub,
.badge {
  font-size: 12px;
  color: #0f766e;
  background: #ecfeff;
  border-radius: 999px;
  padding: 6px 10px;
}

.badge--danger {
  color: #b42318;
  background: #fef3f2;
}

.user-card,
.access-card {
  padding: 14px;
  border-radius: 16px;
  background: #f8fafc;
}

.user-card strong,
.user-card p,
.user-card small,
.access-card p {
  display: block;
  margin: 0;
}

.user-card p,
.user-card small,
.access-card p {
  margin-top: 6px;
  color: #64748b;
  line-height: 1.6;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 12px;
}

.field span {
  font-size: 13px;
  color: #475569;
}

.field input {
  border: 1px solid rgba(148, 163, 184, 0.25);
  border-radius: 14px;
  padding: 10px 12px;
  background: #fff;
  font: inherit;
}

.action-button {
  width: 100%;
  padding: 12px 14px;
  border: 0;
  border-radius: 14px;
  background: linear-gradient(160deg, #2563eb, #0f766e);
  color: white;
  cursor: pointer;
}

.action-button:disabled {
  opacity: 0.7;
  cursor: wait;
}

.action-button--ghost {
  background: #e2e8f0;
  color: #0f172a;
}

.button-row {
  display: grid;
  gap: 10px;
  margin-top: 12px;
}

.message {
  margin: 12px 0 0;
  font-size: 13px;
  line-height: 1.7;
  color: #475569;
}

.message--error {
  color: #b42318;
}

.detail-list {
  display: grid;
  gap: 12px;
  margin: 0;
}

.detail-list div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid rgba(226, 232, 240, 0.9);
}

.detail-list div:last-child {
  padding-bottom: 0;
  border-bottom: 0;
}

.detail-list dt,
.detail-list dd {
  margin: 0;
  font-size: 14px;
}

.detail-list dt {
  color: #64748b;
}

.detail-list dd {
  font-weight: 700;
}

.event-row {
  display: block;
  width: 100%;
  padding: 12px 14px;
  text-align: left;
  border: 0;
  border-radius: 16px;
  background: #f8fafc;
  cursor: pointer;
}

.event-row + .event-row {
  margin-top: 10px;
}

.event-row strong {
  display: block;
  font-size: 14px;
}

.event-row span,
.event-row small {
  display: block;
  margin-top: 6px;
  color: #64748b;
  line-height: 1.6;
}

.source-list {
  display: grid;
  gap: 10px;
}

.source-item {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 14px;
  background: #f8fafc;
}

.source-item span:first-child {
  color: #64748b;
}

.source-item span:last-child {
  font-weight: 700;
}
</style>
