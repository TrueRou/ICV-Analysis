<script setup lang="ts">
import type { GnssData } from '~/composables/useICVApi'
import type { LogEntry } from '~/composables/useGnssRealtimeWs'

defineProps<{
    status: 'disconnected' | 'connecting' | 'connected' | 'error'
    errorMessage: string
    messageCount: number
    lastReceivedAt: number
    lastGnssData: GnssData | null
    eventLog: LogEntry[]
}>()

const expanded = ref(false)

const statusLabel: Record<string, string> = {
    disconnected: '未连接',
    connecting: '连接中',
    connected: '已连接',
    error: '连接异常',
}

const statusColor: Record<string, string> = {
    disconnected: '#6b7280',
    connecting: '#eab308',
    connected: '#22c55e',
    error: '#ef4444',
}

function formatAgo(ts: number) {
    if (!ts) return '--'
    const diff = Math.floor((Date.now() - ts) / 1000)
    if (diff < 1) return '刚刚'
    if (diff < 60) return `${diff}s 前`
    return `${Math.floor(diff / 60)}m ${diff % 60}s 前`
}

function formatSpeed(v: number | undefined) {
    if (v == null) return '--'
    return `${(v * 3.6).toFixed(1)} km/h`
}

</script>

<template>
    <div class="status-panel" :class="{ 'status-panel--expanded': expanded }">
        <button class="status-panel__header" @click="expanded = !expanded">
            <span class="status-dot" :style="{ background: statusColor[status] }" />
            <span class="status-label">{{ statusLabel[status] }}</span>
            <span class="status-meta">{{ messageCount }} 条</span>
            <span class="status-meta">{{ formatAgo(lastReceivedAt) }}</span>
            <span v-if="errorMessage" class="status-error">{{ errorMessage }}</span>
            <svg
                class="status-chevron"
                :class="{ 'status-chevron--up': expanded }"
                xmlns="http://www.w3.org/2000/svg" width="14" height="14" viewBox="0 0 24 24"
                fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"
            ><polyline points="6 9 12 15 18 9" /></svg>
        </button>

        <div v-if="expanded" class="status-panel__body">
            <div class="data-grid">
                <div class="data-cell"><span>纬度</span><strong>{{ lastGnssData?.latitude?.toFixed(7) ?? '--' }}</strong></div>
                <div class="data-cell"><span>经度</span><strong>{{ lastGnssData?.longitude?.toFixed(7) ?? '--' }}</strong></div>
                <div class="data-cell"><span>海拔</span><strong>{{ lastGnssData?.altitude?.toFixed(1) ?? '--' }} m</strong></div>
                <div class="data-cell"><span>速度</span><strong>{{ formatSpeed(lastGnssData?.v) }}</strong></div>
                <div class="data-cell"><span>航向</span><strong>{{ lastGnssData?.heading?.toFixed(1) ?? '--' }}°</strong></div>
                <div class="data-cell"><span>卫星</span><strong>{{ lastGnssData?.nsv1 ?? '--' }} / {{ lastGnssData?.nsv2 ?? '--' }}</strong></div>
            </div>
            <div class="log-area">
                <div v-for="(entry, i) in eventLog" :key="i" class="log-entry">
                    <span class="log-time">{{ entry.time }}</span>
                    <span class="log-badge" :class="`log-badge--${entry.type}`">{{ entry.type }}</span>
                    <span class="log-msg">{{ entry.message }}</span>
                </div>
                <div v-if="eventLog.length === 0" class="log-empty">暂无日志</div>
            </div>
        </div>
    </div>
</template>

<style scoped>
.status-panel {
    position: absolute;
    bottom: 0;
    left: 0;
    right: 0;
    z-index: 10;
    background: rgba(10, 10, 10, 0.88);
    backdrop-filter: blur(12px);
    border-top: 1px solid rgba(255, 255, 255, 0.08);
    color: #e2e8f0;
    font-size: 12px;
}

.status-panel__header {
    display: flex;
    align-items: center;
    gap: 8px;
    width: 100%;
    padding: 8px 14px;
    border: 0;
    background: transparent;
    color: inherit;
    cursor: pointer;
    font-size: 12px;
    text-align: left;
}

.status-dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    flex-shrink: 0;
}

.status-label { font-weight: 600; }
.status-meta { color: #94a3b8; }
.status-error { color: #f87171; margin-left: auto; }

.status-chevron {
    margin-left: auto;
    transition: transform 0.2s;
    color: #94a3b8;
}
.status-chevron--up { transform: rotate(180deg); }

.status-panel__body {
    padding: 0 14px 10px;
}

.data-grid {
    display: grid;
    grid-template-columns: repeat(6, 1fr);
    gap: 6px;
    margin-bottom: 8px;
}

.data-cell {
    display: flex;
    flex-direction: column;
    gap: 2px;
    padding: 6px 8px;
    border-radius: 8px;
    background: rgba(255, 255, 255, 0.06);
}

.data-cell span { font-size: 10px; color: #94a3b8; }
.data-cell strong { font-size: 13px; color: #f8fafc; }

.log-area {
    max-height: 150px;
    overflow-y: auto;
    border-radius: 8px;
    background: rgba(0, 0, 0, 0.3);
    padding: 6px;
}

.log-entry {
    display: flex;
    align-items: center;
    gap: 6px;
    padding: 3px 4px;
    font-family: "SF Mono", "Fira Code", monospace;
    font-size: 11px;
}

.log-time { color: #64748b; flex-shrink: 0; }

.log-badge {
    padding: 0 4px;
    border-radius: 3px;
    font-size: 10px;
    font-weight: 600;
    text-transform: uppercase;
    flex-shrink: 0;
}
.log-badge--info { background: rgba(59, 130, 246, 0.2); color: #93c5fd; }
.log-badge--warn { background: rgba(234, 179, 8, 0.2); color: #fde047; }
.log-badge--error { background: rgba(239, 68, 68, 0.2); color: #fca5a5; }
.log-badge--data { background: rgba(34, 197, 94, 0.15); color: #86efac; }

.log-msg { color: #cbd5e1; }
.log-empty { color: #64748b; text-align: center; padding: 8px; }
</style>
