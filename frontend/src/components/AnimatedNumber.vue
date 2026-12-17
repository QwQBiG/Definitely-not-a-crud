<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'

const props = defineProps({
  value: { type: Number, default: 0 },
  decimals: { type: Number, default: 0 },
  duration: { type: Number, default: 1150 }
})

const current = ref(0)
let frame = 0

function animate(target) {
  cancelAnimationFrame(frame)
  const from = current.value
  const start = performance.now()
  const tick = (now) => {
    const progress = Math.min(1, (now - start) / props.duration)
    const eased = 1 - Math.pow(1 - progress, 4)
    current.value = from + (target - from) * eased
    if (progress < 1) {
      frame = requestAnimationFrame(tick)
    }
  }
  frame = requestAnimationFrame(tick)
}

watch(() => props.value, (value) => animate(Number(value) || 0), { immediate: true })
onBeforeUnmount(() => cancelAnimationFrame(frame))

const formatted = computed(() => {
  return Number(current.value).toLocaleString('zh-CN', {
    minimumFractionDigits: props.decimals,
    maximumFractionDigits: props.decimals
  })
})
</script>

<template>
  <span class="tabular-nums">{{ formatted }}</span>
</template>
