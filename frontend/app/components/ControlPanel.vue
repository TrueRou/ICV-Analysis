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

    <div class="control-shell__vehicle">
      <img src="../assets/images/car_transparent.png" alt="car" class="control-shell__vehicle-image" draggable="false" />
    </div>

    <div class="control-shell__camera">
      <button
        class="control-button"
        @click="toggleVideo"
      >
        <img src="../assets/images/camera_transparent.png" alt="camera" class="control-button__icon control-button__icon--camera" draggable="false" />
      </button>
    </div>
  </div>
</template>

<script setup lang="ts">
const emit = defineEmits<{
  (e: 'toggleVideo'): void
  (e: 'openAdmin'): void
}>()

const toggleVideo = () => {
  emit('toggleVideo')
}

const router = useRouter()

const openAdmin = () => {
  router.push('/admin')
}

</script>

<style scoped>
.control-shell {
  display: grid;
  grid-template-rows: auto 1fr auto;
  align-items: center;
  min-height: 300px;
  height: 300px;
  padding: 14px 8px;
  border-radius: 26px;
  border: 1px solid rgba(148, 163, 184, 0.18);
  background: linear-gradient(180deg, #fdfcf7, #f8f7f0);
}

.control-shell__top,
.control-shell__camera {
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

.control-button__icon--camera {
  width: 112%;
  height: 112%;
}
</style>
