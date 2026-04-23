<script setup lang="ts">
import CameraThumbnail from './CameraThumbnail.vue'

defineProps<{
    frameBuffers: Record<string, ArrayBuffer | null>
    mainPosition?: string
}>()

defineEmits<{
    switchCamera: [position: string]
}>()

const router = useRouter()

function openAdmin() {
    router.push('/admin')
}
</script>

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
                >
            </button>
        </div>

        <div class="surround-grid">
            <div class="surround-grid__cell surround-grid__cell--front" @click="$emit('switchCamera', '正前')">
                <CameraThumbnail :frame-buffer="frameBuffers['正前'] ?? null" position="正前" :active="mainPosition === '正前'" clickable />
            </div>
            <div class="surround-grid__cell surround-grid__cell--fl" @click="$emit('switchCamera', '左前')">
                <CameraThumbnail :frame-buffer="frameBuffers['左前'] ?? null" position="左前" :active="mainPosition === '左前'" clickable />
            </div>
            <div class="surround-grid__cell surround-grid__cell--car">
                <img src="../assets/images/car_transparent.png" alt="car" class="surround-grid__car" draggable="false">
            </div>
            <div class="surround-grid__cell surround-grid__cell--fr" @click="$emit('switchCamera', '右前')">
                <CameraThumbnail :frame-buffer="frameBuffers['右前'] ?? null" position="右前" :active="mainPosition === '右前'" clickable />
            </div>
            <div class="surround-grid__cell surround-grid__cell--rl" @click="$emit('switchCamera', '左后')">
                <CameraThumbnail :frame-buffer="frameBuffers['左后'] ?? null" position="左后" :active="mainPosition === '左后'" clickable />
            </div>
            <div class="surround-grid__cell surround-grid__cell--rr" @click="$emit('switchCamera', '右后')">
                <CameraThumbnail :frame-buffer="frameBuffers['右后'] ?? null" position="右后" :active="mainPosition === '右后'" clickable />
            </div>
            <div class="surround-grid__cell surround-grid__cell--rear" @click="$emit('switchCamera', '正后')">
                <CameraThumbnail :frame-buffer="frameBuffers['正后'] ?? null" position="正后" :active="mainPosition === '正后'" clickable />
            </div>
        </div>
    </div>
</template>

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
