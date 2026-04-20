<template>
  <div class="control-shell">
    <div class="control-shell__top">
      <button
        class="control-button"
        @click="openAdmin"
      >
        <img
          src="../assets/images/setting_transparent.png"
          alt="setting"
          class="control-button__icon control-button__icon--setting"
          draggable="false"
        />
      </button>
    </div>

    <div v-if="hasSurround" class="surround-grid">
      <div class="surround-grid__cell surround-grid__cell--front">
        <CameraThumbnail :frame-buffer="frameBuffers['正前'] ?? null" position="正前" />
      </div>
      <div class="surround-grid__cell surround-grid__cell--fl">
        <CameraThumbnail :frame-buffer="frameBuffers['左前'] ?? null" position="左前" />
      </div>
      <div class="surround-grid__cell surround-grid__cell--car">
        <img src="../assets/images/car_transparent.png" alt="car" class="surround-grid__car" draggable="false" />
      </div>
      <div class="surround-grid__cell surround-grid__cell--fr">
        <CameraThumbnail :frame-buffer="frameBuffers['右前'] ?? null" position="右前" />
      </div>
      <div class="surround-grid__cell surround-grid__cell--rl">
        <CameraThumbnail :frame-buffer="frameBuffers['左后'] ?? null" position="左后" />
      </div>
      <div class="surround-grid__cell surround-grid__cell--rr">
        <CameraThumbnail :frame-buffer="frameBuffers['右后'] ?? null" position="右后" />
      </div>
      <div class="surround-grid__cell surround-grid__cell--rear">
        <CameraThumbnail :frame-buffer="frameBuffers['正后'] ?? null" position="正后" />
      </div>
    </div>

    <div v-else class="control-shell__vehicle">
      <img src="../assets/images/car_transparent.png" alt="car" class="control-shell__vehicle-image" draggable="false" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import CameraThumbnail from './CameraThumbnail.vue'

const props = defineProps<{
  frameBuffers?: Record<string, ArrayBuffer | null>
  cameras?: { position: string; cameraId: string; totalFrames: number }[]
}>()

const emit = defineEmits<{
  (e: 'openAdmin'): void
}>()

const router = useRouter()

const hasSurround = computed(() => !!props.cameras && props.cameras.length > 0)

const openAdmin = () => {
  router.push('/admin')
}
</script>

<style scoped>
.control-shell {
  display: grid;
  grid-template-rows: auto 1fr;
  align-items: center;
  min-height: 300px;
  padding: 14px 8px;
  border-radius: 26px;
  border: 1px solid rgba(148, 163, 184, 0.18);
  background: linear-gradient(180deg, #fdfcf7, #f8f7f0);
}

.control-shell__top {
  display: flex;
  justify-content: center;
}

.control-shell__vehicle {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 0;
}

.control-shell__vehicle-image {
  max-height: 180px;
  max-width: 85%;
  object-fit: contain;
}

.surround-grid {
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  grid-template-rows: auto 1fr 1fr auto;
  grid-template-areas:
    ".     front  .    "
    "fl    car    fr   "
    "rl    car    rr   "
    ".     rear   .    ";
  gap: 4px;
  align-items: center;
  justify-items: center;
  padding: 4px;
  min-height: 0;
}

.surround-grid__cell--front { grid-area: front; }
.surround-grid__cell--fl    { grid-area: fl; }
.surround-grid__cell--car   { grid-area: car; }
.surround-grid__cell--fr    { grid-area: fr; }
.surround-grid__cell--rl    { grid-area: rl; }
.surround-grid__cell--rr    { grid-area: rr; }
.surround-grid__cell--rear  { grid-area: rear; }

.surround-grid__car {
  max-height: 120px;
  max-width: 100%;
  object-fit: contain;
}

.control-button {
  display: flex;
  width: 60px;
  height: 60px;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  border: 0;
  border-radius: 999px;
  background: #f9fbf6;
  cursor: pointer;
  transition: transform 0.2s ease, background 0.2s ease;
}

.control-button:hover {
  transform: scale(1.08);
  background: #ecebe2;
}

.control-button:active {
  transform: scale(0.96);
}

.control-button__icon {
  object-fit: contain;
}

.control-button__icon--setting {
  width: 70%;
  height: 70%;
}
</style>
