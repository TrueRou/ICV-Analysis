<template>
  <div class="panel">
    <!-- ① 预留层 -->
    <div class="top-space"></div>

    <!-- ② 图片层 -->
    <div class="car">
      <img src="../assets/images/car_transparent.png" alt="car" />
    </div>

    <!-- ③ 按钮层 -->
    <div class="controls">
      <button @click="openCamera">
        <img src="../assets/images/camera_transparent.png" alt="camera" />
      </button>
    </div>

    <!-- ④ 底部预留层 -->
    <div class="bottom-space"></div>
  </div>
</template>

<script setup lang="ts">
const emit = defineEmits<{
  (e: "openCamera"): void;
}>();

const openCamera = () => {
  console.log("摄像头按钮触发");
  emit("openCamera");
};
</script>

<style scoped>
/* ✅ 面板 */
.panel {
  width: 30vw;
  min-width: 260px;
  height: 100vh;

  flex-shrink: 0;

  background: #F9FBF6;
  color: #222;

  display: flex;
  flex-direction: column;
  box-sizing: border-box;
  padding: 1.5vw;
}

/* ✅ ① 上预留层 */
.top-space {
  flex: 0 0 12%;
}

/* ✅ ② 图片层 */
.car {
  flex: 0 0 48%;

  display: flex;
  justify-content: center;
  align-items: center;
}

/* 图片自适应 */
.car img {
  max-width: 80%;
  max-height: 80%;
  object-fit: contain;
}

/* ✅ ③ 按钮层 */
.controls {
  flex: 0 0 15%;

  display: flex;
  justify-content: center;
  align-items: center;
}

/* 圆形按钮 */
button {
  width: 4.5vw;
  height: 4.5vw;

  min-width: 60px;
  min-height: 60px;

  max-width: 80px;
  max-height: 80px;

  margin-top:6vh;

  display: flex;
  justify-content: center;
  align-items: center;

  background: #F9FBF6;
  border: none;
  border-radius: 50%;

  cursor: pointer;
  transition: all 0.2s;
  overflow: hidden;   /* ✅ 防止图片溢出 */
}

/* 图片填充按钮 */
button img {
  width: 120%;     /* 控制图标大小 */
  height: 120%;
  object-fit: contain;
}

/* hover效果 */
button:hover {
  background: #e0e0e0;
  transform: scale(1.1);
}

/* 点击效果 */
button:active {
  transform: scale(0.95);
}

/* ✅ ④ 下预留层 */
.bottom-space {
  flex: 0 0 25%;
}

/* 小屏适配 */
@media (max-width: 768px) {
  .panel {
    width: 40vw;
  }

  button {
    font-size: 14px;
  }
}
</style>