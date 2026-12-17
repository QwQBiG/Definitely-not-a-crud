<script setup>
// 数字滚动组件：接收目标数值，在指定时长内用缓动曲线从旧值逐帧过渡到新值，并按固定小数位格式化输出。
// 典型用法是驾驶舱里的 KPI 数字：<AnimatedNumber :value="amountYi" :decimals="2" />。
import { computed, onBeforeUnmount, ref, watch } from 'vue'

// 组件对外的三个属性（由父组件传入）：
// value：最终要显示的目标数字，默认 0；decimals：显示几位小数，默认 0 位；duration：滚动时长，单位毫秒，默认 1150。
const props = defineProps({
  value: { type: Number, default: 0 },
  decimals: { type: Number, default: 0 },
  duration: { type: Number, default: 1150 }
})

// current 是“此刻屏幕上显示的数值”。用 ref 包起来后它就是响应式数据，
// 动画每一帧给它赋新值，模板里的 formatted 会自动重算，界面随之刷新。
const current = ref(0)
// frame 保存最近一次 requestAnimationFrame 的编号（非响应式普通变量即可）。
// 开始新动画或组件销毁时需要凭这个编号取消尚未执行的旧帧回调。
let frame = 0

// 启动一段从“当前显示值”到 target 的过渡动画。
function animate(target) {
  // 先取消上一次未结束的动画，避免新旧两个回调同时改写 current，造成数字来回跳动。
  cancelAnimationFrame(frame)
  // 记录动画起点数值和起点时间戳；后面每一帧都用它们计算已经走过的进度。
  const from = current.value
  const start = performance.now()
  // tick 是每一帧的回调，浏览器会把当前时间戳 now（毫秒）传进来。
  const tick = (now) => {
    // 进度 = 已过时间 ÷ 总时长，用 Math.min(1, …) 封顶到 1，保证动画最后准确停在终点。
    const progress = Math.min(1, (now - start) / props.duration)
    // 缓动曲线 1 - (1 - progress)^4：先快后慢，比匀速变化更接近数字“快速跳动后稳定下来”的感觉。
    const eased = 1 - Math.pow(1 - progress, 4)
    // 按缓动后的比例在起点和目标之间做线性插值，得到这一帧应该显示的中间值。
    current.value = from + (target - from) * eased
    // 进度还没到 1 说明动画未结束，预约下一帧继续调用 tick；到 1 后不再预约，动画自然停止。
    if (progress < 1) {
      frame = requestAnimationFrame(tick)
    }
  }
  // 预约第一帧：浏览器会在下一次重绘前调用 tick。
  frame = requestAnimationFrame(tick)
}

// 监听目标值 props.value：只要它变化就启动一段新动画。
// 回调里先把值转成数字，Number(value) || 0 会把 undefined、NaN 等情况兜底为 0，防止出现无效插值。
// immediate: true 表示创建监听后立刻执行一次，所以组件刚出现时也会播放“从 0 滚到目标值”的入场动画。
watch(() => props.value, (value) => animate(Number(value) || 0), { immediate: true })
// 组件销毁前取消尚未执行的帧回调，避免动画回调继续操作已经卸载的组件。
onBeforeUnmount(() => cancelAnimationFrame(frame))

// formatted 是模板真正显示的文字：依赖 current 和 decimals，
// 用 toLocaleString('zh-CN', …) 按中文习惯加千分位分隔符（例如 1234567.891 → "1,234,567.89"）；
// 同时设置最少和最多小数位都等于 decimals，显示位数才不会随帧变化而忽长忽短。
const formatted = computed(() => {
  return Number(current.value).toLocaleString('zh-CN', {
    minimumFractionDigits: props.decimals,
    maximumFractionDigits: props.decimals
  })
})
</script>

<template>
  <!-- 只渲染格式化后的数字；tabular-nums 是全局样式，让每个数字占相同宽度，滚动时文字不左右抖动。 -->
  <span class="tabular-nums">{{ formatted }}</span>
</template>
