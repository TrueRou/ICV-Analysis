<template>
  <div class="video-box">
    <video
      ref="video"
      :src="src"
      muted
      @error="onError"
      @loadeddata="onLoaded"
    />

    <!-- 无信号 -->
    <div v-if="noSignal" class="no-signal">
      No Signal
    </div>

    <!-- 雷达层 -->
    <canvas ref="canvas" class="overlay"></canvas>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from "vue";

const props = defineProps({
  src: String,
});

const video = ref<HTMLVideoElement>();
const canvas = ref<HTMLCanvasElement>();
let ctx: CanvasRenderingContext2D;

const noSignal = ref(false);

const onLoaded = () => {
  noSignal.value = false;
};

const onError = () => {
  console.warn("视频加载失败:", props.src);
  noSignal.value = true;
};

/* ⭐ 原有功能保留 */
const sync = (time: number) => {
  if (!video.value) return;

  if (Math.abs(video.value.currentTime - time) > 0.3) {
    video.value.currentTime = time;
  }
};

const seek = (time: number) => {
  if (video.value) video.value.currentTime = time;
};

const play = () => video.value?.play();
const pause = () => video.value?.pause();

/* ⭐ 雷达模拟 */
let radarData: any[] = [
  { x: 50, y: 40, w: 60, h: 40, type: "car" },
  { x: 120, y: 80, w: 40, h: 30, type: "person" },
];

const drawRadar = () => {
  if (!ctx || !canvas.value) return;

  ctx.clearRect(0, 0, canvas.value.width, canvas.value.height);

  radarData.forEach((obj) => {
    ctx.strokeStyle = "red";
    ctx.lineWidth = 2;
    ctx.strokeRect(obj.x, obj.y, obj.w, obj.h);

    ctx.fillStyle = "red";
    ctx.fillText(obj.type, obj.x, obj.y - 5);
  });
};

const loop = () => {
  drawRadar();
  requestAnimationFrame(loop);
};

onMounted(() => {
  ctx = canvas.value!.getContext("2d")!;

  canvas.value!.width = video.value!.clientWidth;
  canvas.value!.height = video.value!.clientHeight;

  loop();
});

defineExpose({ seek, play, pause, sync });
</script>

<style scoped>
.video-box {
  position: relative;   /* ⭐关键 */
  width: 100%;
  height: 100%;

  min-height: 0; /* ⭐关键 */
  overflow: hidden;
}

video {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.overlay {
  position: absolute;
  top: 0;
  left: 0;
  pointer-events: none;
}

.no-signal {
  position: absolute;
  top: 0;
  left: 0;

  width: 100%;
  height: 100%;

  display: flex;
  justify-content: center;
  align-items: center;

  color: red;
  font-size: 20px;
  font-weight: bold;

  background: rgba(0, 0, 0, 0.6);
}
</style>