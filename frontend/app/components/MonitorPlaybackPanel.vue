<script setup lang="ts">
defineProps<{
  playbackStart: number
  playbackEnd: number
  playbackIndex: number
  playbackSpeed: number
  isPlaying: boolean
  timelineOptions: Array<{
    index: number
    label: string
    roadName: string
  }>
  playbackSpeedOptions: Array<{
    label: string
    value: number
  }>
}>()

const emit = defineEmits<{
  changeStart: [event: Event]
  changeEnd: [event: Event]
  changeSpeed: [event: Event]
  seek: [event: Event]
  prev: []
  toggle: []
  next: []
}>()
</script>

<template>
  <div class="floating-card floating-card--timeline">
    <div class="section-head">
      <h2>回放控制</h2>
      <span class="section-head__sub">支持起止筛选与倍速播放</span>
    </div>

    <div class="playback-controls">
      <label>
        <span>起点</span>
        <select :value="playbackStart" @change="emit('changeStart', $event)">
          <option v-for="item in timelineOptions" :key="`start-${item.index}`" :value="item.index">
            {{ item.label }}
          </option>
        </select>
      </label>

      <label>
        <span>终点</span>
        <select :value="playbackEnd" @change="emit('changeEnd', $event)">
          <option v-for="item in timelineOptions" :key="`end-${item.index}`" :value="item.index">
            {{ item.label }}
          </option>
        </select>
      </label>

      <label>
        <span>倍速</span>
        <select :value="playbackSpeed" @change="emit('changeSpeed', $event)">
          <option v-for="speed in playbackSpeedOptions" :key="speed.value" :value="speed.value">
            {{ speed.label }}
          </option>
        </select>
      </label>
    </div>

    <div class="slider-row">
      <button type="button" @click="emit('prev')">上一帧</button>
      <button type="button" class="button-primary" @click="emit('toggle')">
        {{ isPlaying ? '暂停' : '播放' }}
      </button>
      <button type="button" @click="emit('next')">下一帧</button>
    </div>

    <input
      class="timeline-slider"
      type="range"
      :min="playbackStart"
      :max="playbackEnd"
      :value="playbackIndex"
      @input="emit('seek', $event)"
    >
    <div class="timeline-meta">
      <span>{{ timelineOptions[playbackStart]?.label }}</span>
      <strong>{{ timelineOptions[playbackIndex]?.label }}</strong>
      <span>{{ timelineOptions[playbackEnd]?.label }}</span>
    </div>
  </div>
</template>

<style scoped>
.floating-card {
  position: absolute;
  padding: 16px 18px;
  border-radius: 22px;
  backdrop-filter: blur(16px);
  background: rgba(255, 255, 255, 0.82);
  border: 1px solid rgba(148, 163, 184, 0.22);
  box-shadow: 0 20px 45px rgba(15, 23, 42, 0.08);
}

.floating-card--timeline {
  right: 18px;
  bottom: 18px;
  width: min(520px, calc(100% - 36px));
  z-index: 3;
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

.section-head__sub {
  font-size: 12px;
  color: #0f766e;
  background: #ecfeff;
  border-radius: 999px;
  padding: 6px 10px;
}

.playback-controls {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
}

.playback-controls label {
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 13px;
  color: #475569;
}

.playback-controls select,
.timeline-slider,
.slider-row button {
  width: 100%;
}

.playback-controls select,
.slider-row button {
  border: 1px solid rgba(148, 163, 184, 0.25);
  border-radius: 14px;
  padding: 10px 12px;
  background: #fff;
  font: inherit;
}

.slider-row {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-top: 12px;
}

.slider-row button {
  cursor: pointer;
}

.button-primary {
  background: linear-gradient(160deg, #2563eb, #0f766e);
  color: #fff;
  border: 0;
}

.timeline-slider {
  margin-top: 14px;
}

.timeline-meta {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-top: 10px;
  font-size: 12px;
  color: #64748b;
}

.timeline-meta strong {
  color: #0f172a;
}

@media (max-width: 1080px) {
  .floating-card--timeline {
    position: static;
    width: 100%;
    margin-top: 14px;
  }

  .playback-controls,
  .slider-row {
    grid-template-columns: 1fr;
  }
}
</style>
