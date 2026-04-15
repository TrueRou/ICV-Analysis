<template>
  <div class="page-shell">
    <!-- ✅ 左侧：你的控制面板 -->
    <aside class="sidebar">
      <ControlPanel @openCamera="toggleCamera" />
    </aside>

    <!-- ✅ 右侧：地图 + 视频叠加 -->
    <main class="map-panel">
      <!-- 地图（始终存在） -->
      <AmapMap />

      <!-- ⭐ 视频层（覆盖地图） -->
      <div v-if="showCamera" class="video-layer">
        <VideoGrid ref="videoGrid" />

        <TimelineBar
          @time-change="onTimeChange"
          @play="onPlay"
          @pause="onPause"
        />
      </div>
    </main>
  </div>
</template>

<script setup lang="ts">
import { ref } from "vue";

// ⭐引入你的组件
import ControlPanel from "~/components/ControlPanel.vue";
import VideoGrid from "~/components/VideoGrid.vue";
import TimelineBar from "~/components/TimelineBar.vue";

// ⭐前端A的地图组件
import AmapMap from "~/components/AmapMap.vue";

const showCamera = ref(false);
const videoGrid = ref();

// ⭐按钮开关
const toggleCamera = () => {
  console.log("切换视频层:", !showCamera.value);
  showCamera.value = !showCamera.value;
};

// ⭐时间同步
const onTimeChange = (time: number) => {
  videoGrid.value?.syncToTime?.(time) || videoGrid.value?.seekAll(time);
};

// ⭐播放控制
const onPlay = () => {
  videoGrid.value?.playAll();
};

const onPause = () => {
  videoGrid.value?.pauseAll();
};
</script>

<style scoped>
/* 页面结构 */
.page-shell {
  display: grid;
  grid-template-columns: 30vw minmax(0, 1fr); /* ⭐左30% */
  width: 100%;
  height: 100vh;        /* ⭐关键：统一基准高度 */
  overflow: hidden;     /* ⭐防止子元素撑高 */
}

/* 左侧 */
.sidebar {
  background: #fff;
  border-right: 1px solid #ddd;
  overflow: hidden;
}

/* 右侧地图区域 */
.map-panel {
  position: relative;
  width: 100%;
  height: 100%;
}

/* ⭐关键：视频覆盖层 */
.video-layer {
  position: absolute;
  top: 0;
  left: 0;

  width: 100%;
  height: 100%;

  display: flex;
  flex-direction: column;

  background: #000;
  z-index: 999;

  overflow: hidden;
}

/* ⭐视频区 */
.video-layer > :first-child {
  flex: 1;
  min-height: 0;
}

/* ⭐进度条强制固定底部 */
.video-layer > :last-child {
  flex-shrink: 0;
  height: 60px;
}

</style>
