<template>
<div class="timeline">
  <!-- ⭐新增播放按钮 -->
  <button @click="togglePlay">
    {{ playing ? "⏸" : "▶" }}
  </button>

  <input
    type="range"
    min="0"
    max="600"
    step="0.1"
    v-model="current"
    @input="onChange"
  />
  <span>{{ current.toFixed(1) }} s</span>
</div>
</template>

<script setup lang="ts">
import { ref } from "vue";

const emit = defineEmits(["time-change", "play", "pause"]); // ⭐新增

const current = ref(0);
const playing = ref(false); // ⭐新增

const onChange = () => {
  emit("time-change", current.value);
};

// ⭐新增
const togglePlay = () => {
  playing.value = !playing.value;

  if (playing.value) emit("play");
  else emit("pause");
};
</script>

<style scoped>
.timeline {
  display: flex;
  align-items: center;
  gap: 10px;

  padding: 10px;

  background: #111;  
  color: white;

  width: 100%;
  height: 60px;       /* ⭐关键：避免被压没 */

  box-sizing: border-box;

  flex-shrink: 0;
}

/* 播放按钮 */
.timeline button {
  background: rgba(255,255,255,0.1);
  border: none;
  color: white;
  border-radius: 6px;
  padding: 5px 10px;
  cursor: pointer;
}

/* 滑条 */
.timeline input[type="range"] {
  flex: 1;
}

/* 时间文字 */
.timeline span {
  color: #fff;
  font-size: 12px;
  min-width: 70px;
  text-align: right;
}
</style>
