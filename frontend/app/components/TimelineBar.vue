<template>
  <div class="box-border flex h-15 w-full shrink-0 items-center gap-2.5 bg-[#111] p-2.5 text-white">
    <button class="cursor-pointer rounded-md border-0 bg-white/10 px-2.5 py-1.25 text-white" @click="togglePlay">
      {{ playing ? '⏸' : '▶' }}
    </button>

    <input
      v-model="current"
      class="flex-1"
      type="range"
      min="0"
      max="600"
      step="0.1"
      @input="onChange"
    />
    <span class="min-w-17.5 text-right text-xs text-white">{{ current.toFixed(1) }} s</span>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue'

const emit = defineEmits<{
  (e: 'time-change', time: number): void
  (e: 'play'): void
  (e: 'pause'): void
}>()

const current = ref(0)
const playing = ref(false)

const onChange = () => {
  emit('time-change', current.value)
}

const togglePlay = () => {
  playing.value = !playing.value

  if (playing.value)
    emit('play')
  else
    emit('pause')
}
</script>
  gap: 10px;
