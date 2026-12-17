<script setup>
// 通用 ECharts 图表组件：父组件只负责传入 option 配置，本组件统一处理初始化、配置更新、尺寸自适应与销毁。
// 这样驾驶舱里的柱状图、环形图、折线图等可以复用同一套生命周期逻辑。
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'

// 对外属性：
// option：ECharts 图表配置对象（必填），包含坐标轴、提示框、系列数据、颜色等全部绘制规则；
// height：图表容器的高度字符串，默认 '320px'，驾驶舱会根据面板需要传入不同值。
const props = defineProps({
  option: { type: Object, required: true },
  height: { type: String, default: '320px' }
})

// container 通过模板 ref 拿到图表挂载用的真实 div 元素。
const container = ref(null)
// chart 保存 ECharts 实例。它只是绘图工具对象，不需要响应式，所以用普通变量；
// 为 null 表示还没有初始化过。
let chart = null
// observer 保存 ResizeObserver 实例，用于监听容器尺寸变化（例如侧栏折叠、窗口缩放）。
let observer = null

// 把最新的 props.option 绘制到容器里。既用于首次渲染，也用于配置更新后重绘。
function render() {
  // 容器还没挂载好时直接返回，避免对 null 调用 echarts.init。
  if (!container.value) return
  // 只在第一次调用时初始化：使用 canvas 渲染。之后复用同一个实例，
  // 避免每次更新都创建新 canvas 造成闪烁，也防止旧实例占用内存无法释放。
  if (!chart) {
    chart = echarts.init(container.value, null, { renderer: 'canvas' })
  }
  // setOption 的第二个参数传 true（notMerge）：用新配置完整替换旧配置，
  // 这样切换指标或维度变化后，不会残留上一次的系列和数据映射。
  chart.setOption(props.option, true)
}

// 监听 option：深度监听对象内部任意层级的字段，一旦指标、数据或提示文案变化就重新调用 render。
watch(() => props.option, render, { deep: true })

// 挂载完成后：模板中的 div 此时已经存在，先画第一遍图，再开始监听容器尺寸。
onMounted(() => {
  render()
  // 容器宽高改变时调用 chart.resize()，ECharts 会按新的像素尺寸重算画布和图形位置；
  // chart?.resize() 的可选链写法保证实例不存在时也不会报错。
  observer = new ResizeObserver(() => chart?.resize())
  observer.observe(container.value)
})

// 组件卸载前清理资源：停止监听容器尺寸 → 销毁 ECharts 实例（释放 canvas 与内部事件）→ 清空引用。
// 不执行这些清理，反复进入、离开驾驶舱会让废弃的图表实例一直留在内存里。
onBeforeUnmount(() => {
  observer?.disconnect()
  chart?.dispose()
  chart = null
})
</script>

<template>
  <!-- 图表挂载点：ref="container" 供脚本取得该元素；:style 把 height 属性绑定成内联高度。 -->
  <div ref="container" class="base-chart" :style="{ height }"></div>
</template>

<style scoped>
/* 图表区域占满父容器宽度；min-width: 0 允许它在 Grid / Flex 布局中被压缩而不撑破父面板。 */
.base-chart {
  width: 100%;
  min-width: 0;
}
</style>
