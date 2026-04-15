<script setup lang="ts">
import { computed } from 'vue'
import { useMonitorDemo } from '../composables/useMonitorDemo'
import type { MonitorMode } from '../types/monitor'

const props = withDefaults(defineProps<{
  initialMode?: MonitorMode
}>(), {
  initialMode: 'realtime'
})

const monitor = useMonitorDemo(props.initialMode)

const modeOptions: { label: string, value: MonitorMode, hint: string }[] = [
  { label: '实时模式', value: 'realtime', hint: '持续刷新车辆位置和感知信息' },
  { label: '回放模式', value: 'playback', hint: '按时间轴回看历史轨迹' },
  { label: '分析模式', value: 'analysis', hint: '查看某一时刻的详细目标' }
]

const currentPointLabel = computed(() =>
  monitor.currentPoint.value ? `${monitor.currentPoint.value.roadName} · ${monitor.formatClock(monitor.currentPoint.value.timestamp)}` : '--'
)

function onMapSelect(pointId: string) {
  const index = monitor.allPoints.findIndex(point => point.id === pointId)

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
</script>

<template>
  <div class="dashboard">
    <header class="hero-card">
      <div class="hero-card__copy">
        <p class="hero-card__eyebrow">Front-end A / 高艺芸</p>
        <h1 class="hero-card__title">地图监控与历史轨迹展示工作台</h1>
        <p class="hero-card__text">
          这版前端先把你负责的核心链路做完整：高德地图加载、车辆实时定位、历史轨迹回放、关键时刻分析视角，
          后面只要把 mock 数据替换成后端 GNSS/回放接口即可。
        </p>
      </div>

      <div class="hero-card__meta">
        <div class="meta-chip">
          <span class="meta-chip__label">当前定位</span>
          <strong>{{ currentPointLabel }}</strong>
        </div>
        <div class="meta-chip">
          <span class="meta-chip__label">回放进度</span>
          <strong>{{ monitor.playbackProgress.value }}%</strong>
        </div>
      </div>
    </header>

    <section class="topbar">
      <div class="mode-switch">
        <button
          v-for="item in modeOptions"
          :key="item.value"
          class="mode-button"
          :class="{ 'mode-button--active': monitor.mode.value === item.value }"
          type="button"
          @click="monitor.setMode(item.value)"
        >
          <span>{{ item.label }}</span>
          <small>{{ item.hint }}</small>
        </button>
      </div>

      <div class="stats-grid">
        <article v-for="item in monitor.stats.value" :key="item.label" class="stat-card">
          <span class="stat-card__label">{{ item.label }}</span>
          <strong class="stat-card__value">{{ item.value }}</strong>
        </article>
      </div>
    </section>

    <section class="content-grid">
      <ControlPanel
        :current-point="monitor.currentPoint.value"
        :highlighted-events="monitor.highlightedEvents.value"
        @select-event="onMapSelect"
      />

      <main class="map-stage">
        <AmapMonitorMap
          :points="monitor.displayedTrack.value"
          :current-point="monitor.currentPoint.value"
          :selected-point="monitor.selectedPoint.value"
          :mode="monitor.mode.value"
          @select-point="onMapSelect"
        />

        <div class="floating-card floating-card--legend">
          <p>地图图层</p>
          <div class="legend-list">
            <span><i class="dot dot--blue" /> 当前车辆</span>
            <span><i class="dot dot--orange" /> 分析点位</span>
            <span><i class="line" /> 历史轨迹</span>
          </div>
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
      </main>

      <aside class="panel stack">
        <article class="info-card">
          <div class="section-head">
            <h2>分析明细</h2>
            <span class="section-head__sub">{{ monitor.selectedPoint.value?.roadName }}</span>
          </div>
          <p class="analysis-note">{{ monitor.selectedPoint.value?.note }}</p>
          <div class="target-list">
            <article v-for="target in monitor.targetSummary.value" :key="target.id" class="target-card">
              <div>
                <strong>{{ target.label }}</strong>
                <p>{{ target.typeLabel }} · {{ target.distance }} m</p>
              </div>
              <span>{{ target.confidenceLabel }}</span>
            </article>
          </div>
        </article>

        <article class="info-card">
          <div class="section-head">
            <h2>时间轴</h2>
            <span class="section-head__sub">点击可进入分析模式</span>
          </div>
          <div class="timeline-list">
            <button
              v-for="item in monitor.timelineOptions.value"
              :key="item.index"
              class="timeline-item"
              :class="{ 'timeline-item--active': monitor.selectedPoint.value?.id === monitor.allPoints[item.index]?.id }"
              type="button"
              @click="monitor.setAnalysisPoint(item.index)"
            >
              <strong>{{ item.label }}</strong>
              <span>{{ item.roadName }}</span>
            </button>
          </div>
        </article>
      </aside>
    </section>
  </div>
</template>

<style scoped>
:global(body) {
  margin: 0;
  font-family: "Microsoft YaHei", "PingFang SC", sans-serif;
  background:
    radial-gradient(circle at top left, rgba(37, 99, 235, 0.08), transparent 28%),
    radial-gradient(circle at bottom right, rgba(15, 118, 110, 0.1), transparent 32%),
    #eef4ff;
  color: #0f172a;
}

:global(*) {
  box-sizing: border-box;
}

.dashboard {
  min-height: 100vh;
  padding: 24px;
}

.hero-card,
.topbar,
.panel,
.floating-card {
  backdrop-filter: blur(16px);
  background: rgba(255, 255, 255, 0.82);
  border: 1px solid rgba(148, 163, 184, 0.22);
  box-shadow: 0 20px 45px rgba(15, 23, 42, 0.08);
}

.hero-card {
  display: flex;
  justify-content: space-between;
  gap: 20px;
  padding: 28px;
  border-radius: 28px;
}

.hero-card__copy {
  max-width: 780px;
}

.hero-card__eyebrow {
  margin: 0 0 10px;
  font-size: 13px;
  letter-spacing: 0.08em;
  text-transform: uppercase;
  color: #2563eb;
  font-weight: 700;
}

.hero-card__title {
  margin: 0;
  font-size: clamp(28px, 4vw, 44px);
  line-height: 1.1;
}

.hero-card__text {
  margin: 14px 0 0;
  max-width: 720px;
  font-size: 15px;
  line-height: 1.8;
  color: #475569;
}

.hero-card__meta {
  display: grid;
  grid-template-columns: repeat(2, minmax(150px, 1fr));
  gap: 14px;
  align-self: stretch;
}

.meta-chip {
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 8px;
  min-width: 150px;
  padding: 16px 18px;
  border-radius: 20px;
  background: linear-gradient(160deg, #0f172a, #1e3a8a);
  color: white;
}

.meta-chip__label {
  font-size: 12px;
  opacity: 0.76;
}

.topbar {
  display: grid;
  gap: 16px;
  margin-top: 20px;
  padding: 20px;
  border-radius: 26px;
}

.mode-switch {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.mode-button {
  display: flex;
  flex-direction: column;
  gap: 6px;
  align-items: flex-start;
  padding: 18px;
  border: 0;
  border-radius: 18px;
  background: #f8fafc;
  color: #334155;
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease, background 0.2s ease;
}

.mode-button span {
  font-size: 16px;
  font-weight: 700;
}

.mode-button small {
  font-size: 12px;
  line-height: 1.6;
  color: #64748b;
}

.mode-button:hover,
.mode-button--active {
  transform: translateY(-2px);
  background: linear-gradient(160deg, #dbeafe, #ecfeff);
  box-shadow: 0 18px 30px rgba(37, 99, 235, 0.12);
}

.stats-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}

.stat-card {
  padding: 16px 18px;
  border-radius: 18px;
  background: linear-gradient(180deg, #ffffff, #f8fafc);
  border: 1px solid rgba(148, 163, 184, 0.14);
}

.stat-card__label {
  display: block;
  font-size: 12px;
  color: #64748b;
}

.stat-card__value {
  display: block;
  margin-top: 8px;
  font-size: 24px;
}

.content-grid {
  display: grid;
  grid-template-columns: 310px minmax(0, 1fr) 320px;
  gap: 18px;
  margin-top: 20px;
  min-height: calc(100vh - 280px);
}

.map-stage {
  position: relative;
  min-height: 760px;
}

.floating-card--legend {
  position: absolute;
  top: 18px;
  left: 18px;
}

.floating-card p {
  margin: 0 0 10px;
  font-weight: 700;
}

.legend-list {
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
  font-size: 13px;
  color: #334155;
}

.legend-list span {
  display: inline-flex;
  align-items: center;
  gap: 8px;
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

.timeline-item {
  display: block;
  width: 100%;
  padding: 12px 14px;
  text-align: left;
  border: 0;
  border-radius: 16px;
  background: #f8fafc;
  cursor: pointer;
}

.timeline-item + .timeline-item {
  margin-top: 10px;
}

.timeline-item strong {
  display: block;
  font-size: 14px;
}

.timeline-item span {
  display: block;
  margin-top: 6px;
  color: #64748b;
  line-height: 1.6;
}

.timeline-item--active {
  background: linear-gradient(160deg, #dbeafe, #ecfeff);
}

.analysis-note {
  margin: 0 0 14px;
  line-height: 1.8;
  color: #475569;
}

.target-list {
  display: grid;
  gap: 10px;
}

.target-card {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: center;
  padding: 14px;
  border-radius: 16px;
  background: #f8fafc;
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

.timeline-list {
  max-height: 430px;
  overflow: auto;
  padding-right: 2px;
}

@media (max-width: 1440px) {
  .content-grid {
    grid-template-columns: 290px minmax(0, 1fr);
  }

  .content-grid > .panel:last-child {
    grid-column: 1 / -1;
  }
}

@media (max-width: 1080px) {
  .dashboard {
    padding: 16px;
  }

  .hero-card {
    flex-direction: column;
  }

  .hero-card__meta,
  .mode-switch,
  .stats-grid,
  .content-grid {
    grid-template-columns: 1fr;
  }

  .map-stage {
    min-height: 620px;
  }
}
</style>
