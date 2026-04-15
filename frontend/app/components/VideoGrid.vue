<template>
  <div class="grid">
    <VideoPlayer v-for="(v, i) in videos" :key="i" ref="players" :src="v" />
  </div>
</template>

<script setup lang="ts">
import { ref } from "vue";
import VideoPlayer from "./VideoPlayer.vue";

const players = ref([]);

const videos = [
  "/videos/front.mp4",
  "/videos/rear.mp4",
  "/videos/left.mp4",
  "/videos/right.mp4",
  "/videos/side1.mp4",
  "/videos/side2.mp4",
];

// ⭐新增：统一时间同步（核心）
const syncToTime = (time: number) => {
  players.value.forEach((p: any) => {
    if (p.sync) {
      p.sync(time);
    } else {
      p.seek(time); // 兼容旧逻辑
    }
  });
};

// ✅ 原有代码保留
const seekAll = (time: number) => {
  players.value.forEach((p: any) => p.seek(time));
};

const playAll = () => {
  players.value.forEach((p: any) => p.play());
};

const pauseAll = () => {
  players.value.forEach((p: any) => p.pause());
};

// ⭐新增 expose
defineExpose({ seekAll, playAll, pauseAll, syncToTime });
</script>

<style scoped>
.grid {
  flex: 1;
  display: grid;
  grid-template-columns: repeat(3, 1fr); /* 3列更像车机 */
  grid-template-rows: repeat(2, 1fr);
  gap: 5px;

  min-height: 0;

  overflow: hidden;
}
</style>