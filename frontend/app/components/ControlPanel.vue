<template>
  <div class="flex h-screen w-[30vw] min-w-65 shrink-0 flex-col bg-[#F9FBF6] p-[1.5vw] text-[#222] max-md:w-[40vw] select-none cursor-default [&_*:focus]:outline-none">
    <div class="basis-[12%]">
      <button
        class="flex h-[4.5vw] w-[4.5vw] min-h-15 min-w-15 max-h-20 max-w-20 cursor-pointer items-center justify-center overflow-hidden rounded-full border-0 bg-[#F9FBF6] transition-all duration-200 hover:scale-110 hover:bg-[#e0e0e0] active:scale-95"
        @click="openAdmin"
      >
        <img
          src="../assets/images/setting_transparent.png"
          alt="setting"
          class="h-[70%] w-[70%] object-contain"
          draggable="false"
        />
      </button>
    </div>

    <div class="flex basis-[48%] items-center justify-center">
      <img src="../assets/images/car_transparent.png" alt="car" class="max-h-[80%] max-w-[80%] object-contain" draggable="false" />
    </div>

    <div class="flex basis-[15%] items-center justify-center">
      <button
        class="mt-[6vh] flex h-[4.5vw] w-[4.5vw] min-h-15 min-w-15 max-h-20 max-w-20 cursor-pointer items-center justify-center overflow-hidden rounded-full border-0 bg-[#F9FBF6] transition-all duration-200 hover:scale-110 hover:bg-[#e0e0e0] active:scale-95"
        @click="openCamera"
      >
        <img src="../assets/images/camera_transparent.png" alt="camera" class="h-[120%] w-[120%] object-contain" draggable="false" />
      </button>
    </div>

    <div class="basis-[25%]"></div>
  </div>
</template>

<script setup lang="ts">
const emit = defineEmits<{
  (e: 'openCamera'): void
  (e: 'openAdmin'): void
}>()

const openCamera = () => {
  emit('openCamera')
}

const router = useRouter()

const openAdmin = () => {
  router.push('/admin')
}

</script>