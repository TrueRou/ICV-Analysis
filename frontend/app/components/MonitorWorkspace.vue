<script setup lang="ts">
import { computed } from 'vue'
import { useMonitorLive } from '../composables/useMonitorLive'
import type { MonitorMode } from '../types/monitor'

const props = withDefaults(defineProps<{
  initialMode?: MonitorMode
}>(), {
  initialMode: 'realtime'
})

const monitor = useMonitorLive(props.initialMode)

const modeOptions: { label: string, value: MonitorMode }[] = [
  { label: '实时', value: 'realtime' },
  { label: '回放', value: 'playback' },
  { label: '分析', value: 'analysis' }
]

const currentPointLabel = computed(() =>
  monitor.currentPoint.value
    ? `${monitor.currentPoint.value.roadName} · ${monitor.formatClock(monitor.currentPoint.value.timestamp)}`
    : '--'
)

function onMapSelect(pointId: string) {
  const index = monitor.allPoints.value.findIndex(point => point.id === pointId)

  if (index >= 0) {
    monitor.setAnalysisPoint(index)
  }
}

function onPlaybackStartChange(event: Event) {
  const value = Number((event.target as HTMLSelectElement).value)
  monitor.setPlaybackRange(value, monitor.playbackEnd.value)
}

function onPlaybackEndChange(event: Event) {
  const value = Number((event.target as HTMLSelectElement).value)
  monitor.setPlaybackRange(monitor.playbackStart.value, value)
}

function onPlaybackSpeedChange(event: Event) {
  const value = Number((event.target as HTMLSelectElement).value)
  monitor.setPlaybackSpeed(value)
}

function onPlaybackSeek(event: Event) {
  const value = Number((event.target as HTMLInputElement).value)
  monitor.seekPlayback(value)
}

function onUsernameInput(value: string) {
  monitor.username.value = value
}

function onPasswordInput(value: string) {
  monitor.password.value = value
}
</script>

<template>
  <div class="workspace">
    <div class="workspace__frame">
      <aside class="workspace__left">
        <div class="left-top">
          <div class="vehicle-card">
            <div class="vehicle-card__body">
              <div class="vehicle-card__roof" />
              <div class="vehicle-card__window vehicle-card__window--front" />
              <div class="vehicle-card__window vehicle-card__window--rear" />
            </div>
            <p>车辆姿态</p>
          </div>

          <div class="video-placeholder">
            <div class="video-placeholder__icon">🎥</div>
            <p>视频区域由前端 B 接入</p>
          </div>
        </div>

        <ControlPanel
          :current-point="monitor.currentPoint.value"
          :highlighted-events="monitor.highlightedEvents.value"
          :username="monitor.username.value"
          :password="monitor.password.value"
          :auth-loading="monitor.authLoading.value"
          :auth-error="monitor.authError.value"
          :current-user="monitor.currentUser.value"
          :current-access="monitor.currentAccess.value"
          :backend-connected="monitor.backendConnected.value"
          :loading="monitor.loading.value"
          :error-message="monitor.errorMessage.value"
          :source-summary="monitor.sourceSummary.value"
          @select-event="onMapSelect"
          @update-username="onUsernameInput"
          @update-password="onPasswordInput"
          @login="monitor.login()"
          @logout="monitor.logout()"
          @refresh-gnss="monitor.loadAllGnssData()"
        />
      </aside>

      <main class="workspace__right">
        <header class="map-header">
          <div>
            <p class="map-header__eyebrow">前端 A / 右侧地图区域</p>
            <h1>地图监控与轨迹回放</h1>
          </div>

          <div class="map-header__actions">
            <span class="map-pill">{{ currentPointLabel }}</span>
            <div class="mode-switch">
              <button
                v-for="item in modeOptions"
                :key="item.value"
                class="mode-switch__button"
                :class="{ 'mode-switch__button--active': monitor.mode.value === item.value }"
                type="button"
                @click="monitor.setMode(item.value)"
              >
                {{ item.label }}
              </button>
            </div>
          </div>
        </header>

        <section class="map-stats">
          <article v-for="item in monitor.stats.value" :key="item.label" class="map-stat">
            <span>{{ item.label }}</span>
            <strong>{{ item.value }}</strong>
          </article>
        </section>

        <section class="map-stage">
          <AmapMonitorMap
            :points="monitor.displayedTrack.value"
            :current-point="monitor.currentPoint.value"
            :selected-point="monitor.selectedPoint.value"
            :mode="monitor.mode.value"
            @select-point="onMapSelect"
          />

          <div class="map-overlay">
            <span>地图区域（前端 A）</span>
          </div>

          <div class="legend-card">
            <span><i class="dot dot--blue" /> 当前车辆</span>
            <span><i class="dot dot--orange" /> 分析点位</span>
            <span><i class="line" /> 历史轨迹</span>
          </div>

          <TimelineBar
            :playback-start="monitor.playbackStart.value"
            :playback-end="monitor.playbackEnd.value"
            :playback-index="monitor.playbackIndex.value"
            :playback-speed="monitor.playbackSpeed.value"
            :is-playing="monitor.isPlaying.value"
            :timeline-options="monitor.timelineOptions.value"
            :playback-speed-options="monitor.playbackSpeedOptions"
            @change-start="onPlaybackStartChange"
            @change-end="onPlaybackEndChange"
            @change-speed="onPlaybackSpeedChange"
            @seek="onPlaybackSeek"
            @prev="monitor.stepPlayback(-1)"
            @toggle="monitor.togglePlayback()"
            @next="monitor.stepPlayback(1)"
          />
        </section>

        <section class="analysis-panel">
          <div class="analysis-panel__header">
            <h2>分析明细</h2>
            <span>{{ monitor.selectedPoint.value?.roadName }}</span>
          </div>

          <p class="analysis-panel__note">{{ monitor.selectedPoint.value?.note }}</p>

          <div class="analysis-panel__targets">
            <article v-for="target in monitor.targetSummary.value" :key="target.id" class="target-card">
              <div>
                <strong>{{ target.label }}</strong>
                <p>{{ target.typeLabel }} · {{ target.distance }} m</p>
              </div>
              <span>{{ target.confidenceLabel }}</span>
            </article>
          </div>
        </section>
      </main>
    </div>
  </div>
</template>

<style scoped>
:global(body) {
  margin: 0;
  font-family: "Microsoft YaHei", "PingFang SC", sans-serif;
  background: #f3f4ef;
  color: #111827;
}

:global(*) {
  box-sizing: border-box;
}

.workspace {
  min-height: 100vh;
  padding: 16px;
  background:
    radial-gradient(circle at top left, rgba(15, 23, 42, 0.04), transparent 18%),
    #f3f4ef;
}

.workspace__frame {
  display: grid;
  grid-template-columns: 360px minmax(0, 1fr);
  min-height: calc(100vh - 32px);
  border-radius: 24px;
  overflow: hidden;
  border: 1px solid #d6d3d1;
  background: #fffdfa;
  box-shadow: 0 24px 60px rgba(15, 23, 42, 0.08);
}

.workspace__left {
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 20px;
  background: linear-gradient(180deg, #fffef8, #fbfaf4);
  border-right: 1px solid #e7e5e4;
}

.left-top {
  display: grid;
  gap: 16px;
}

.vehicle-card,
.video-placeholder {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  min-height: 180px;
  border-radius: 24px;
  border: 1px solid #e7e5e4;
  background: #fff;
}

.vehicle-card p,
.video-placeholder p {
  margin: 12px 0 0;
  font-size: 13px;
  color: #78716c;
}

.vehicle-card__body {
  position: relative;
  width: 88px;
  height: 156px;
  border: 2px solid #94a3b8;
  border-radius: 34px;
  background: linear-gradient(180deg, #fff, #f8fafc);
}

.vehicle-card__roof {
  position: absolute;
  top: 18px;
  left: 18px;
  right: 18px;
  bottom: 18px;
  border: 2px solid #cbd5e1;
  border-radius: 28px;
}

.vehicle-card__window {
  position: absolute;
  left: 22px;
  right: 22px;
  height: 24px;
  border: 2px solid #cbd5e1;
  background: #f8fafc;
}

.vehicle-card__window--front {
  top: 18px;
  border-radius: 14px 14px 6px 6px;
}

.vehicle-card__window--rear {
  bottom: 18px;
  border-radius: 6px 6px 14px 14px;
}

.video-placeholder__icon {
  font-size: 38px;
}

.workspace__right {
  display: grid;
  grid-template-rows: auto auto minmax(0, 1fr) auto;
  gap: 14px;
  padding: 18px;
  background: #0a0a0a;
}

.map-header {
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: center;
  color: #fafaf9;
}

.map-header h1 {
  margin: 0;
  font-size: 30px;
  font-weight: 700;
}

.map-header__eyebrow {
  margin: 0 0 6px;
  font-size: 12px;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  color: #94a3b8;
}

.map-header__actions {
  display: flex;
  flex-direction: column;
  gap: 10px;
  align-items: flex-end;
}

.map-pill {
  display: inline-flex;
  align-items: center;
  padding: 8px 14px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.08);
  color: #e7e5e4;
  font-size: 13px;
}

.mode-switch {
  display: inline-flex;
  padding: 4px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.08);
}

.mode-switch__button {
  padding: 8px 16px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: #d6d3d1;
  cursor: pointer;
}

.mode-switch__button--active {
  background: #f8fafc;
  color: #0f172a;
}

.map-stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.map-stat {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 14px 16px;
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.08);
  color: #fafaf9;
}

.map-stat span {
  font-size: 12px;
  color: #cbd5e1;
}

.map-stat strong {
  font-size: 22px;
}

.map-stage {
  position: relative;
  min-height: 620px;
  border-radius: 24px;
  overflow: hidden;
  border: 1px solid rgba(255, 255, 255, 0.08);
}

.map-overlay {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: rgba(255, 255, 255, 0.45);
  pointer-events: none;
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 0.04em;
}

.legend-card {
  position: absolute;
  top: 18px;
  left: 18px;
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
  padding: 12px 14px;
  border-radius: 999px;
  background: rgba(15, 23, 42, 0.68);
  color: #f8fafc;
  backdrop-filter: blur(10px);
  z-index: 2;
}

.legend-card span {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
}

.dot {
  width: 10px;
  height: 10px;
  border-radius: 999px;
}

.dot--blue {
  background: #2563eb;
}

.dot--orange {
  background: #f97316;
}

.line {
  width: 18px;
  height: 3px;
  border-radius: 999px;
  background: #93c5fd;
}

.analysis-panel {
  padding: 18px;
  border-radius: 20px;
  background: rgba(255, 255, 255, 0.08);
  color: #fafaf9;
}

.analysis-panel__header {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: center;
}

.analysis-panel__header h2,
.analysis-panel__note {
  margin: 0;
}

.analysis-panel__header span {
  padding: 6px 10px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.08);
  color: #cbd5e1;
  font-size: 12px;
}

.analysis-panel__note {
  margin-top: 10px;
  color: #cbd5e1;
  line-height: 1.8;
}

.analysis-panel__targets {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-top: 14px;
}

.target-card {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: center;
  padding: 14px;
  border-radius: 16px;
  background: rgba(248, 250, 252, 0.92);
  color: #0f172a;
}

.target-card strong,
.target-card p,
.target-card span {
  margin: 0;
}

.target-card p {
  margin-top: 6px;
  color: #64748b;
  font-size: 13px;
}

.target-card span {
  font-size: 13px;
  font-weight: 700;
  color: #ea580c;
}

@media (max-width: 1400px) {
  .workspace__frame {
    grid-template-columns: 320px minmax(0, 1fr);
  }

  .analysis-panel__targets {
    grid-template-columns: 1fr 1fr;
  }
}

@media (max-width: 1080px) {
  .workspace__frame {
    grid-template-columns: 1fr;
  }

  .workspace__left {
    border-right: 0;
    border-bottom: 1px solid #e7e5e4;
  }

  .map-header,
  .map-header__actions {
    align-items: flex-start;
  }

  .map-stats,
  .analysis-panel__targets {
    grid-template-columns: 1fr;
  }
}
</style>
