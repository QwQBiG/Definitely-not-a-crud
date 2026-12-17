<script setup>
// 数据驾驶舱页面：从后端一次取回年度汇总数据，用 KPI 卡片、四个 ECharts 图表与一张明细表多角度展示。
// 页面自身只做展示与格式转换：数字汇总、排序、占比、提成均由后端统计接口计算，切换排行指标时重新请求。
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
// 通用图表组件（负责 ECharts 初始化、更新、自适应和销毁）与数字滚动组件（负责把数值动画到目标值）。
import BaseChart from '@/components/BaseChart.vue'
import AnimatedNumber from '@/components/AnimatedNumber.vue'
// statsApi.dashboard 取统计数据；exportSales 触发浏览器下载销售记录 Excel。
import { exportSales, statsApi } from '@/api'
// 登录状态仓库：只有管理员能看到“导入数据”快捷按钮。
import { useAuthStore } from '@/stores/auth'

// router 用来跳转到导入页；auth 用来判断当前用户是否为管理员。
const router = useRouter()
const auth = useAuthStore()

// 驾驶舱统计数据。null 表示还没有成功拿到数据；成功后是一个对象，包含：
// overview（年度总览）、brands（各品牌统计）、regions（各地区统计）、quarters（各季度统计）、
// brandQuarterMatrix（品牌 × 季度销量矩阵，每项含 brandName、quarter、salesQuantity、salesAmount）。
const data = ref(null)
// 首次加载中：为 true 时模板只显示骨架屏（4 个 KPI 占位 + 2 个图表占位），不渲染真实数据区。
const loading = ref(true)
// 刷新中（手动刷新或切换指标时的非首次加载）：为 true 时刷新图标旋转、品牌图变暗，但保留旧数据继续显示。
const refreshing = ref(false)
// 是否正在导出 Excel：防止重复点击，并让导出按钮显示旋转图标与“导出中…”文字。
const exporting = ref(false)
// 最近一次加载失败的错误说明。首次加载失败且没有旧数据时用于整页错误状态；
// 刷新失败但仍有旧数据时，error 非空用于显示“当前展示的是上一次成功获取的数据”的提示条，并在下次成功时清空。
const error = ref('')
// 品牌销售排行当前使用的指标字段名，默认销售额。它决定请求后端的 sortBy，也决定柱状图取哪个字段、如何格式化。
const metric = ref('salesAmount')
// 最近一次成功加载时的时间字符串（时:分:秒），显示在洞察条右侧“更新于 …”。
const updatedAt = ref('')

// 品牌排行可切换的三个指标：value 与后端品牌统计对象的字段名及接口 sortBy 参数对应，label 是按钮上显示的中文。
const metricOptions = [
  { value: 'salesAmount', label: '销售额' },
  { value: 'salesQuantity', label: '销售量' },
  { value: 'estimatedCommission', label: '预计提成' }
]

// 三套图表配色：
// brandPalette 为五个固定品牌指定专属颜色，保证同一品牌在柱状图、圆点、表格和品牌矩阵里颜色一致；
// regionPalette 按地区在数组中的顺序循环取色，用于环形图、右侧进度条与洞察条圆点；
// fallbackPalette 在品牌不在字典中时按索引循环兜底，避免出现无颜色或报错。
const brandPalette = {
  红旗: '#e8c078',
  中华: '#e09362',
  昌河: '#6aa9e0',
  东风: '#57cbb4',
  吉利: '#a591ee'
}
const regionPalette = ['#e8c078', '#5ac8b0', '#6f9fe8', '#e18d68', '#a58ce8']
const fallbackPalette = ['#e8c078', '#57cbb4', '#6aa9e0', '#e09362', '#a591ee', '#e18d68']

// 年度总览对象。用可选链和空对象兜底，数据未加载或字段缺失时模板读取各字段得到 undefined，不会抛异常。
const overview = computed(() => data.value?.overview || {})
// 全年销售额换算为“亿元”：后端以元为单位，除以 100000000；Number(… || 0) 保证参与运算的是数字，空值按 0 显示。
const amountYi = computed(() => Number(overview.value.totalSalesAmount || 0) / 100000000)
// 预计销售提成同样从元换算为亿元，供徽章数字滚动显示。
const commissionYi = computed(() => Number(overview.value.estimatedCommission || 0) / 100000000)

// 数据洞察文案（字符串数组）。没有数据时返回空数组，模板不会渲染任何洞察条目。
const insights = computed(() => {
  if (!data.value) return []
  // 销售额最高的品牌：先复制一份品牌数组再按销售额从高到低排序，取第一名。
  // 使用展开运算符复制是为了不改变原数组顺序，避免影响其它视图；比较前用 Number 转成数字防止字符串相减出错。
  const salesLeader = [...data.value.brands].sort((a, b) => Number(b.salesAmount) - Number(a.salesAmount))[0]
  // 地区贡献最高者直接取 regions[0]，依赖后端已按销售额从高到低返回的顺序。
  const regionLeader = data.value.regions[0]
  // 销量最高的季度：同样是复制后按销售量降序排列取第一名。
  const quarterLeader = [...data.value.quarters].sort((a, b) => b.salesQuantity - a.salesQuantity)[0]
  // 每项存在时才生成对应句子，不存在的用空字符串占位；最后 filter(Boolean) 去掉空项，返回纯文案数组。
  return [
    salesLeader ? `${salesLeader.brandName}领跑销售额，占比 ${salesLeader.sharePercent}%` : '',
    regionLeader ? `${regionLeader.region}市场贡献最高，占总销售额 ${regionLeader.sharePercent}%` : '',
    quarterLeader ? `${quarterLeader.quarterLabel}销量最旺，达到 ${Number(quarterLeader.salesQuantity).toLocaleString('zh-CN')} 辆` : ''
  ].filter(Boolean)
})

// 金额格式化：转成数字后保留两位小数并加千分位，空值按 0 处理；用于提示框、表格与精确金额说明。
function money(value) {
  return Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

// 根据品牌名称取展示颜色：入参 name 是品牌名，index 是它在列表中的序号（默认 0）。
// 字典里有就用品牌专属色，没有就用兜底色板按 index 取模循环取色。
function colorOfBrand(name, index = 0) {
  return brandPalette[name] || fallbackPalette[index % fallbackPalette.length]
}

// 从一条品牌统计对象 stat 中取出“当前所选指标”的数值：输入 stat，输出数字。
// 选销售量时取 salesQuantity；选预计提成时取 estimatedCommission；其余情况（默认销售额）取 salesAmount。
function metricValue(stat) {
  if (metric.value === 'salesQuantity') return Number(stat.salesQuantity)
  if (metric.value === 'estimatedCommission') return Number(stat.estimatedCommission)
  return Number(stat.salesAmount)
}

// 把指标数值格式化成带单位的显示文字：输入 value（后端以元或辆为单位的原始数值），输出字符串。
// 销售量 → 加千分位的“N 辆”；销售额与预计提成 → 除以一亿后保留两位小数的“¥ N 亿”。
function metricText(value) {
  if (metric.value === 'salesQuantity') return `${Number(value).toLocaleString('zh-CN')} 辆`
  if (metric.value === 'estimatedCommission') return `¥ ${(Number(value) / 100000000).toFixed(2)} 亿`
  return `¥ ${(Number(value) / 100000000).toFixed(2)} 亿`
}

// 品牌排行柱状图横轴刻度格式化：输入轴上的数值 value，输出刻度文案。
// 销售量达到 1000 时以 k 为单位取整（例如 2500 → 3k），否则直接显示数字；金额类指标统一换算为亿元并取整。
function axisText(value) {
  if (metric.value === 'salesQuantity') {
    return value >= 1000 ? `${Math.round(value / 1000)}k` : value
  }
  return `${Math.round(value / 100000000)}亿`
}

// 品牌销售排行横向柱状图的 ECharts 配置。依赖数据里的 brands 与当前 metric，任一变化都会重新生成配置。
const brandOption = computed(() => {
  const stats = data.value?.brands || []
  // 按当前指标取出每家品牌的数值，顺序与 stats 一致（后端已按当前指标降序返回）。
  const values = stats.map(metricValue)
  return {
    // 动画时长与缓动；grid 为四周边距，右边界留出空间给柱子右侧的数值标签。
    animationDuration: 950,
    animationEasing: 'cubicOut',
    grid: { left: 74, right: 104, top: 10, bottom: 6 },
    tooltip: {
      // trigger: 'axis' 表示鼠标移到某一行时按坐标轴触发提示；axisPointer.type: 'shadow' 显示整行浅色背景阴影。
      trigger: 'axis',
      axisPointer: { type: 'shadow', shadowStyle: { color: 'rgba(255,255,255,.035)' } },
      backgroundColor: 'rgba(9,17,31,.96)',
      borderColor: 'rgba(232,192,120,.28)',
      borderWidth: 1,
      padding: [12, 15],
      textStyle: { color: '#eff4fc', fontSize: 12.5 },
      // formatter 由 ECharts 调用：params 是提示数据数组，params[0].dataIndex 给出当前行下标，
      // 用它从 stats 取回完整品牌统计对象，再拼出包含品牌、类别、销售额、销量、预计提成、质保与提成比例的 HTML。
      formatter(params) {
        const item = stats[params[0].dataIndex]
        return `<div style="font-family:Segoe UI,Microsoft YaHei;min-width:178px">
          <div style="font-weight:700;font-size:14px;margin-bottom:8px;color:${colorOfBrand(item.brandName)}">${item.brandName}<span style="font-size:10px;color:#93a3bc;margin-left:8px;font-weight:400">${item.categoryName}</span></div>
          <div style="display:flex;justify-content:space-between;gap:26px"><span style="color:#9eb0c9">销售额</span><b>¥ ${money(item.salesAmount)}</b></div>
          <div style="display:flex;justify-content:space-between;gap:26px;margin-top:4px"><span style="color:#9eb0c9">销售量</span><b>${Number(item.salesQuantity).toLocaleString('zh-CN')} 辆</b></div>
          <div style="display:flex;justify-content:space-between;gap:26px;margin-top:4px"><span style="color:#9eb0c9">预计提成</span><b style="color:#f2d594">¥ ${money(item.estimatedCommission)}</b></div>
          <div style="margin-top:8px;padding-top:7px;border-top:1px solid rgba(255,255,255,.08);color:#92a5bf;font-size:11px">${item.warrantyYears} 年质保 · 提成比例 ${item.commissionRatePercent}%</div>
        </div>`
      }
    },
    xAxis: {
      // 数值轴：刻度数量和标签格式化由 axisText 决定；只保留虚线网格，不显示轴线与刻度小竖线。
      type: 'value',
      splitNumber: 4,
      axisLabel: { color: 'rgba(176,194,221,.46)', fontSize: 10.5, formatter: axisText, fontFamily: 'Bahnschrift' },
      splitLine: { lineStyle: { color: 'rgba(255,255,255,.055)', type: 'dashed' } },
      axisLine: { show: false },
      axisTick: { show: false }
    },
    yAxis: {
      // 类目轴：数据是品牌名称；inverse: true 反转类目顺序，让 stats 的第一名显示在最上方。
      type: 'category',
      inverse: true,
      data: stats.map((item) => item.brandName),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#e2eaf6', fontSize: 13, fontWeight: 600, margin: 16 }
    },
    series: [
      {
        // 只有一组横向柱状图：barWidth 为柱宽，showBackground 为每根柱子铺一条半透明的背景轨道。
        type: 'bar',
        barWidth: 18,
        showBackground: true,
        backgroundStyle: { color: 'rgba(255,255,255,.045)', borderRadius: 10 },
        data: values.map((value, index) => {
          // 每个数据项单独配置样式：按品牌取色，做从左到右由半透明到实色再到浅金的渐变，并加同色发光阴影。
          const color = colorOfBrand(stats[index].brandName, index)
          return {
            value,
            itemStyle: {
              borderRadius: [0, 10, 10, 0],
              color: {
                type: 'linear', x: 0, y: 0, x2: 1, y2: 0,
                colorStops: [
                  { offset: 0, color: color + '55' },
                  { offset: 0.55, color },
                  { offset: 1, color: '#ffe8b5' }
                ]
              },
              shadowBlur: 14,
              shadowColor: color + '55'
            }
          }
        }),
        label: {
          // 数值标签显示在柱子右端，文字由 metricText 格式化，色为浅金；每根柱子延迟 90ms 依次开始生长。
          show: true,
          position: 'right',
          distance: 11,
          color: '#f0d9a9',
          fontFamily: 'Bahnschrift',
          fontSize: 12.5,
          fontWeight: 600,
          formatter(params) { return metricText(params.value) }
        },
        animationDelay: (index) => index * 90
      }
    ]
  }
})

// 区域销售结构的南丁格尔玫瑰环形图配置。入参无，依赖 data.regions；环的中心与右侧列表都由这一份数据驱动。
const regionOption = computed(() => {
  const regions = data.value?.regions || []
  return {
    animationDuration: 1000,
    // 环形图按数据项触发提示：params.dataIndex 对应当前扇区在 regions 中的下标，据此取地区对象拼出 HTML。
    tooltip: {
      trigger: 'item',
      backgroundColor: 'rgba(9,17,31,.96)',
      borderColor: 'rgba(232,192,120,.28)',
      borderWidth: 1,
      padding: [12, 15],
      textStyle: { color: '#eff4fc', fontSize: 12.5 },
      formatter(params) {
        const item = regions[params.dataIndex]
        return `<div style="min-width:168px"><div style="font-weight:700;font-size:14px;margin-bottom:7px">${item.region}市场</div>
          <div style="display:flex;justify-content:space-between;gap:24px"><span style="color:#9eb0c9">销售额</span><b>¥ ${money(item.salesAmount)}</b></div>
          <div style="display:flex;justify-content:space-between;gap:24px;margin-top:4px"><span style="color:#9eb0c9">销售量</span><b>${Number(item.salesQuantity).toLocaleString('zh-CN')} 辆</b></div>
          <div style="display:flex;justify-content:space-between;gap:24px;margin-top:4px"><span style="color:#9eb0c9">销售额占比</span><b style="color:#f2d594">${item.sharePercent}%</b></div></div>`
      }
    },
    series: [
      {
        // 饼图通过半径区间挖空中心形成环形；roseType: 'radius' 让扇区半径随销售额变化；
        // 深色描边和圆角把相邻扇区分开，默认隐藏标签与引导线，悬停时扇区放大并带金色阴影。
        type: 'pie',
        radius: ['54%', '80%'],
        center: ['50%', '50%'],
        roseType: 'radius',
        startAngle: 100,
        avoidLabelOverlap: true,
        itemStyle: { borderColor: '#0c1525', borderWidth: 5, borderRadius: 8 },
        label: { show: false },
        labelLine: { show: false },
        emphasis: { scale: true, scaleSize: 6, itemStyle: { shadowBlur: 22, shadowColor: 'rgba(232,192,120,.35)' } },
        data: regions.map((item, index) => ({
          // 每块扇区：名称是地区名，大小取销售额（转数字），颜色按地区下标在 regionPalette 中循环取用。
          name: item.region,
          value: Number(item.salesAmount),
          itemStyle: { color: regionPalette[index % regionPalette.length] }
        }))
      }
    ]
  }
})

// 季度销售节奏的柱线组合图配置。依赖 data.quarters；柱形表示销售量，折线表示换算为亿元的销售额。
const quarterOption = computed(() => {
  const quarters = data.value?.quarters || []
  return {
    animationDuration: 1000,
    // 网格顶部留出 54px 给图例；containLabel: true 保证坐标轴文字不被裁掉。
    grid: { left: 18, right: 24, top: 54, bottom: 8, containLabel: true },
    // 图例位于右上角，文字和颜色跟随下方两个系列的名称；提示框也是按坐标轴触发，用 dataIndex 取对应季度的数据。
    legend: {
      top: 0, right: 4, itemWidth: 14, itemHeight: 7, itemGap: 20,
      textStyle: { color: '#aebdd4', fontSize: 11.5 },
      data: ['销售量（辆）', '销售额（亿元）']
    },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'line', lineStyle: { color: 'rgba(232,192,120,.35)', type: 'dashed' } },
      backgroundColor: 'rgba(9,17,31,.96)', borderColor: 'rgba(232,192,120,.28)', borderWidth: 1,
      padding: [12, 15], textStyle: { color: '#eff4fc', fontSize: 12.5 },
      formatter(params) {
        const item = quarters[params[0].dataIndex]
        return `<div style="min-width:165px"><div style="font-weight:700;margin-bottom:7px">${item.quarterLabel}</div>
          <div style="display:flex;justify-content:space-between;gap:22px"><span style="color:#9eb0c9">销售量</span><b>${Number(item.salesQuantity).toLocaleString('zh-CN')} 辆</b></div>
          <div style="display:flex;justify-content:space-between;gap:22px;margin-top:4px"><span style="color:#9eb0c9">销售额</span><b style="color:#f2d594">¥ ${money(item.salesAmount)}</b></div></div>`
      }
    },
    xAxis: {
      // 横轴是四个季度的中文标签。
      type: 'category',
      data: quarters.map((item) => item.quarterLabel),
      axisLine: { lineStyle: { color: 'rgba(255,255,255,.09)' } },
      axisTick: { show: false },
      axisLabel: { color: '#aebdd4', fontSize: 12, margin: 13 }
    },
    // 两个纵轴：第一个（索引 0）给柱形销售量使用，第二个（索引 1）给折线销售额（亿元）使用。
    // 这样量级不同的“辆”和“亿元”能画在同一张图里，左右各读各的刻度。
    yAxis: [
      {
        type: 'value', name: '销量', nameTextStyle: { color: 'rgba(176,194,221,.42)', fontSize: 10.5, padding: [0, 24, 4, 0] },
        axisLabel: { color: 'rgba(176,194,221,.44)', fontFamily: 'Bahnschrift', fontSize: 10.5 },
        splitLine: { lineStyle: { color: 'rgba(255,255,255,.055)', type: 'dashed' } }
      },
      {
        type: 'value', name: '销售额（亿）', nameTextStyle: { color: 'rgba(176,194,221,.42)', fontSize: 10.5, padding: [0, 0, 4, 0] },
        axisLabel: { color: 'rgba(176,194,221,.44)', fontFamily: 'Bahnschrift', fontSize: 10.5 },
        splitLine: { show: false }
      }
    ],
    series: [
      {
        // 系列一：金色渐变圆角柱，表示销售量；悬停时加金色阴影强调。
        name: '销售量（辆）', type: 'bar', barWidth: 24,
        data: quarters.map((q) => Number(q.salesQuantity)),
        itemStyle: {
          borderRadius: [7, 7, 2, 2],
          color: {
            type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
            colorStops: [{ offset: 0, color: '#f5d995' }, { offset: 0.55, color: '#d9a55d' }, { offset: 1, color: 'rgba(122,81,44,.3)' }]
          }
        },
        emphasis: { itemStyle: { shadowBlur: 20, shadowColor: 'rgba(232,192,120,.35)' } }
      },
      {
        // 系列二：青绿色平滑折线配浅色面积渐变，表示销售额；
        // 通过 yAxisIndex: 1 绑定到右侧纵轴，数据先把元除以一亿再保留两位小数，因此右侧刻度单位为亿元。
        name: '销售额（亿元）', type: 'line', yAxisIndex: 1, smooth: true, symbol: 'circle', symbolSize: 8,
        data: quarters.map((q) => Number((Number(q.salesAmount) / 100000000).toFixed(2))),
        lineStyle: { width: 2.5, color: '#6ad8c0', shadowBlur: 12, shadowColor: 'rgba(106,216,192,.45)' },
        itemStyle: { color: '#07101d', borderColor: '#6ad8c0', borderWidth: 2.5 },
        areaStyle: {
          color: {
            type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
            colorStops: [{ offset: 0, color: 'rgba(106,216,192,.24)' }, { offset: 1, color: 'rgba(106,216,192,0)' }]
          }
        }
      }
    ]
  }
})

// 品牌季度销量矩阵的堆叠柱状图配置。依赖 data.brandQuarterMatrix 与 data.brands。
// 每个季度是一根堆叠柱，柱子内部按品牌分段，因此既能看每季总量，也能比较各品牌在季内的结构。
const matrixOption = computed(() => {
  const matrix = data.value?.brandQuarterMatrix || []
  const brands = data.value?.brands || []
  // 品牌顺序与颜色下标取自 brands；四个季度名称固定。
  const order = brands.map((item) => item.brandName)
  const quarterNames = ['1季度', '2季度', '3季度', '4季度']
  return {
    animationDuration: 950,
    grid: { left: 16, right: 16, top: 50, bottom: 8, containLabel: true },
    legend: {
      top: 0, left: 'center', itemWidth: 11, itemHeight: 11, itemGap: 17, icon: 'roundRect',
      textStyle: { color: '#aebdd4', fontSize: 11.5 }
    },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow', shadowStyle: { color: 'rgba(255,255,255,.035)' } },
      backgroundColor: 'rgba(9,17,31,.96)', borderColor: 'rgba(232,192,120,.28)', borderWidth: 1,
      padding: [12, 15], textStyle: { color: '#eff4fc', fontSize: 12.5 },
      formatter(params) {
        // params[0].axisValue 是当前季度的标签（如“1季度”）。去掉“季度”两字转成数字 1～4，
        // 再在矩阵数据中按“品牌名 + 季度数字”精确查找对应销量记录。
        const qLabel = params[0].axisValue
        const quarter = Number(qLabel.replace('季度', ''))
        let html = `<div style="min-width:190px"><div style="font-weight:700;margin-bottom:8px">${qLabel} · 品牌销量结构</div>`
        // 遍历所有系列（每个品牌一个系列）：找到该品牌当季的记录就追加一行，
        // 行内显示系列颜色的圆点、品牌名、销量（辆）与销售额（亿元）。找不到则不显示，避免出现空数据。
        params.forEach((p) => {
          const item = matrix.find((m) => m.brandName === p.seriesName && m.quarter === quarter)
          if (!item) return
          html += `<div style="display:flex;align-items:center;justify-content:space-between;gap:22px;margin-top:4px"><span><i style="display:inline-block;width:7px;height:7px;border-radius:50%;background:${p.color};margin-right:7px"></i>${p.seriesName}</span><b>${Number(item.salesQuantity).toLocaleString('zh-CN')} 辆<small style="font-weight:400;color:#8fa3bf;margin-left:8px">¥${(Number(item.salesAmount) / 100000000).toFixed(2)}亿</small></b></div>`
        })
        return html + '</div>'
      }
    },
    xAxis: {
      // 横轴固定为四个季度，纵轴为堆叠后的销量数值。
      type: 'category', data: quarterNames,
      axisLine: { lineStyle: { color: 'rgba(255,255,255,.09)' } }, axisTick: { show: false },
      axisLabel: { color: '#aebdd4', fontSize: 12, margin: 13 }
    },
    yAxis: {
      type: 'value', axisLabel: { color: 'rgba(176,194,221,.44)', fontFamily: 'Bahnschrift', fontSize: 10.5 },
      splitLine: { lineStyle: { color: 'rgba(255,255,255,.055)', type: 'dashed' } }
    },
    // 每个品牌生成一个系列：type 为柱状，barWidth 34；stack: 'sales' 让同季度所有品牌的柱子堆叠在同一根上。
    series: order.map((name, index) => ({
      name, type: 'bar', stack: 'sales', barWidth: 34,
      itemStyle: { color: colorOfBrand(name, index), borderRadius: [2, 2, 0, 0] },
      emphasis: { focus: 'series', itemStyle: { shadowBlur: 16, shadowColor: colorOfBrand(name, index) } },
      // 每个系列固定给出 1～4 四个季度的数据：在矩阵中查“品牌 + 季度”记录，存在就取销售量的数字，缺失就补 0 保持位置对齐。
      data: [1, 2, 3, 4].map((q) => {
        const item = matrix.find((m) => m.brandName === name && m.quarter === q)
        return item ? Number(item.salesQuantity) : 0
      })
    }))
  }
})

// 加载驾驶舱数据：入参 initial 为 true 表示首次加载（显示骨架屏，失败时清空旧数据）；
// 默认 false 表示手动刷新或切换指标后的重新加载（只显示刷新态，保留当前画面）。无返回值。
// 请求时把当前 metric 作为 sortBy、固定 desc 降序传给后端，因此 brands 的顺序与指标联动。
async function loadDashboard(initial = false) {
  // 根据加载类型切换 loading 或 refreshing；两者最终都在 finally 中复位。
  if (initial) loading.value = true
  else refreshing.value = true
  try {
    // 等待接口返回整包统计数据。
    const result = await statsApi.dashboard({ sortBy: metric.value, order: 'desc' })
    // 成功：替换数据、清空旧的错误提示，并记录当前的本地时间（时:分:秒）作为“更新于”时间。
    data.value = result
    error.value = ''
    updatedAt.value = new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', second: '2-digit' })
  } catch (err) {
    // 首次加载失败且没有可展示的数据：清空 data，让模板显示整页错误态；
    // 若已有旧数据（刷新失败），则保留旧数据只记录错误，由模板显示“当前展示的是上一次成功获取的数据”提示条。
    if (initial) data.value = null
    error.value = err.message || '统计数据加载失败'
  } finally {
    // 无论成功失败都结束加载与刷新状态，让骨架屏消失、按钮停止转圈。
    loading.value = false
    refreshing.value = false
  }
}

// 切换品牌排行指标：入参 value 是 metricOptions 里的指标字段名。
// 点击当前已选指标时直接返回，避免无意义的重新请求；真正切换时只更新 metric，
// 随后的重新加载由下方 watch(metric, …) 负责触发。
function selectMetric(value) {
  if (metric.value === value) return
  metric.value = value
}

// 导出 Excel：exporting 防止连续点击产生多次下载；exportSales() 负责请求文件并触发浏览器下载。
// 成功给出查看浏览器下载的提示，失败显示错误原因，finally 中恢复按钮状态并停止旋转图标。
async function doExport() {
  if (exporting.value) return
  exporting.value = true
  try {
    await exportSales()
    ElMessage.success('Excel 已导出，请查看浏览器下载')
  } catch (err) {
    ElMessage.error(err.message || '导出失败')
  } finally {
    exporting.value = false
  }
}

// 监听当前指标：指标一旦变化就以“非首次加载”方式重新请求数据（sortBy 随 metric 改变），
// 刷新期间保留旧图表，而不是退回骨架屏。watch 不会在注册时立即执行，首次加载由下面 onMounted 触发。
watch(metric, () => loadDashboard(false))
// 组件挂载后执行首次加载（initial = true），显示骨架屏直到接口返回。
onMounted(() => loadDashboard(true))
</script>

<template>
  <!-- 驾驶舱根容器：深蓝底的整页仪表盘，内容由加载状态、错误状态和真实数据三选一渲染。 -->
  <div class="dashboard">
    <!-- 顶部标题与操作区：左侧是英文眉题、主标题和根据数据有无切换的说明文字；右侧是刷新、导出和管理员可见的导入按钮。 -->
    <section class="dash-heading">
      <div>
        <div class="dash-eyebrow"><span></span> EXECUTIVE COCKPIT · ANNUAL OVERVIEW</div>
        <h1>全年销售<span>数据驾驶舱</span></h1>
        <p v-if="data">基于 {{ overview.recordCount }} 条地区 × 季度 × 品牌汇总记录实时计算，金额按成交单价快照精确汇总。</p>
        <p v-else>正在连接销售数据服务…</p>
      </div>
      <!-- 操作按钮组：ghost-action 是浅色描边按钮，gold-action 是金色主按钮；spinning 类让图标旋转提示请求进行中。 -->
      <div class="dash-actions">
        <!-- 刷新按钮：点击调用 loadDashboard(false) 重新请求当前指标的数据，刷新期间图标旋转但不清空旧画面。 -->
        <button class="ghost-action" :class="{ spinning: refreshing }" @click="loadDashboard(false)">
          <el-icon :size="16"><Refresh /></el-icon><span>刷新数据</span>
        </button>
        <!-- 导出按钮：点击 doExport 下载 Excel，导出期间图标旋转并把文字切换为“导出中…”。 -->
        <button class="ghost-action" :class="{ spinning: exporting }" @click="doExport">
          <el-icon :size="16"><Download /></el-icon><span>{{ exporting ? '导出中…' : '导出 Excel' }}</span>
        </button>
        <!-- 导入入口：v-if="auth.isAdmin" 只让管理员看到，点击用 router.push('/import') 跳转到数据导入页。 -->
        <button v-if="auth.isAdmin" class="gold-action" @click="router.push('/import')">
          <el-icon :size="16"><UploadFilled /></el-icon><span>导入数据</span>
        </button>
      </div>
    </section>

    <!-- 首次加载态：4 个 KPI 骨架块 + 2 个高图表骨架块，占位尺寸与真实内容相近，加载完成时页面不突然跳动。 -->
    <template v-if="loading">
      <div class="skeleton-kpis">
        <div v-for="i in 4" :key="i" class="skeleton-block"></div>
      </div>
      <div class="skeleton-charts">
        <div class="skeleton-block tall"></div>
        <div class="skeleton-block tall"></div>
      </div>
    </template>

    <!-- 首次加载失败且没有任何可展示数据：整页错误态，显示错误说明与“重新加载”按钮（再次走首次加载流程）。 -->
    <div v-else-if="error && !data" class="dash-error">
      <div class="error-icon"><el-icon :size="30"><Warning /></el-icon></div>
      <h3>暂时无法读取驾驶舱数据</h3>
      <p>{{ error }}</p>
      <button class="gold-action" @click="loadDashboard(true)"><el-icon><Refresh /></el-icon>重新加载</button>
    </div>

    <!-- 数据主体：只有 data 存在时才渲染。下面依次是刷新错误提示、洞察条、KPI 卡片、图表与经营透视表。 -->
    <template v-else-if="data">
      <!-- 刷新失败但仍有旧数据时的行内提示：error 非空即显示，说明当前画面是上一次成功获取的数据。 -->
      <div v-if="error" class="inline-warning"><el-icon><WarningFilled /></el-icon>{{ error }}，当前显示上一次成功获取的数据。</div>

      <!-- 数据洞察条：左侧是“数据洞察 / INSIGHTS”标签，中间遍历 insights 生成带色点的洞察句，右侧是最近一次成功加载的时间。 -->
      <div class="insight-strip">
        <div class="insight-label"><span class="spark"><el-icon><MagicStick /></el-icon></span><div><small>数据洞察</small><strong>INSIGHTS</strong></div></div>
        <div class="insight-items">
          <!-- 每条洞察：颜色圆点按 index 从 regionPalette 取色，文字由 insights 计算属性生成；key 使用下标（文案数组顺序稳定）。 -->
          <div v-for="(item, index) in insights" :key="index" class="insight-item">
            <i :style="{ background: regionPalette[index] }"></i><span>{{ item }}</span>
          </div>
        </div>
        <div class="sync-time"><span class="live-dot"></span>更新于 {{ updatedAt }}</div>
      </div>

      <!-- 四个 KPI 卡片：每张卡包含指标名、图标、滚动数字、补充说明和右下角静态装饰折线。 -->
      <section class="kpi-grid">
        <!-- KPI 1 全年销售额：主数字由 amountYi（单位亿元）驱动滚动动画并保留两位小数，底部用 money() 展示精确到分的原始金额；右下角 SVG 是固定的装饰折线，不随数据变化。 -->
        <article class="kpi-card kpi-gold">
          <div class="kpi-top">
            <span class="kpi-label">全年销售额</span>
            <span class="kpi-icon"><el-icon :size="21"><Money /></el-icon></span>
          </div>
          <div class="kpi-value"><small>¥</small><AnimatedNumber :value="amountYi" :decimals="2" /><em>亿</em></div>
          <div class="kpi-foot">
            <span>精确金额 ¥{{ money(overview.totalSalesAmount) }}</span>
          </div>
          <svg class="kpi-spark" viewBox="0 0 180 52" preserveAspectRatio="none">
            <defs><linearGradient id="sparkGold" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#e8c078" stop-opacity=".38"/><stop offset="1" stop-color="#e8c078" stop-opacity="0"/></linearGradient></defs>
            <path d="M1 42 C22 38 28 26 44 29 S70 35 86 22 S110 6 128 16 S152 28 179 4 V52 H1Z" fill="url(#sparkGold)"/>
            <path d="M1 42 C22 38 28 26 44 29 S70 35 86 22 S110 6 128 16 S152 28 179 4" fill="none" stroke="#e8c078" stroke-width="2" stroke-linecap="round"/>
          </svg>
        </article>

        <!-- KPI 2 全年销售量：主数字由 overview.totalQuantity 驱动滚动动画，decimals 为 0 表示不显示小数；底部补充该数据包含的汇总记录数与地区数。 -->
        <article class="kpi-card kpi-blue">
          <div class="kpi-top">
            <span class="kpi-label">全年销售量</span>
            <span class="kpi-icon"><el-icon :size="21"><Van /></el-icon></span>
          </div>
          <div class="kpi-value"><AnimatedNumber :value="Number(overview.totalQuantity)" :decimals="0" /><em>辆</em></div>
          <div class="kpi-foot"><span>{{ overview.recordCount }} 条汇总记录 · {{ overview.regionCount }} 大区域</span></div>
          <svg class="kpi-spark" viewBox="0 0 180 52" preserveAspectRatio="none">
            <defs><linearGradient id="sparkBlue" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#77aef0" stop-opacity=".4"/><stop offset="1" stop-color="#77aef0" stop-opacity="0"/></linearGradient></defs>
            <path d="M1 36 C24 44 30 22 52 30 S82 40 102 22 S128 30 146 14 S164 10 179 18 V52 H1Z" fill="url(#sparkBlue)"/>
            <path d="M1 36 C24 44 30 22 52 30 S82 40 102 22 S128 30 146 14 S164 10 179 18" fill="none" stroke="#77aef0" stroke-width="2" stroke-linecap="round"/>
          </svg>
        </article>

        <!-- KPI 3 预计销售提成：主数字由 commissionYi（单位亿元）驱动滚动，底部用 money() 展示精确到分的原始提成金额。 -->
        <article class="kpi-card kpi-mint">
          <div class="kpi-top">
            <span class="kpi-label">预计销售提成</span>
            <span class="kpi-icon"><el-icon :size="21"><Medal /></el-icon></span>
          </div>
          <div class="kpi-value"><small>¥</small><AnimatedNumber :value="commissionYi" :decimals="2" /><em>亿</em></div>
          <div class="kpi-foot"><span>精确值 ¥{{ money(overview.estimatedCommission) }}</span></div>
          <svg class="kpi-spark" viewBox="0 0 180 52" preserveAspectRatio="none">
            <defs><linearGradient id="sparkMint" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#63d5bc" stop-opacity=".4"/><stop offset="1" stop-color="#63d5bc" stop-opacity="0"/></linearGradient></defs>
            <path d="M1 44 C20 36 35 41 54 32 S84 18 104 27 S134 20 152 11 S168 8 179 6 V52 H1Z" fill="url(#sparkMint)"/>
            <path d="M1 44 C20 36 35 41 54 32 S84 18 104 27 S134 20 152 11 S168 8 179 6" fill="none" stroke="#63d5bc" stroke-width="2" stroke-linecap="round"/>
          </svg>
        </article>

        <!-- KPI 4 品牌矩阵：显示参与统计的品牌总数，底部说明覆盖的地区市场数与季度数；图标和折线同样为静态装饰。 -->
        <article class="kpi-card kpi-rose">
          <div class="kpi-top">
            <span class="kpi-label">品牌矩阵</span>
            <span class="kpi-icon"><el-icon :size="21"><PriceTag /></el-icon></span>
          </div>
          <div class="kpi-value"><AnimatedNumber :value="Number(overview.brandCount)" :decimals="0" /><em>个品牌</em></div>
          <div class="kpi-foot"><span>{{ overview.regionCount }} 个地区市场 · 4 个季度完整覆盖</span></div>
          <svg class="kpi-spark" viewBox="0 0 180 52" preserveAspectRatio="none">
            <defs><linearGradient id="sparkRose" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#e59a7c" stop-opacity=".4"/><stop offset="1" stop-color="#e59a7c" stop-opacity="0"/></linearGradient></defs>
            <path d="M1 28 C20 18 34 34 54 30 S82 12 104 20 S132 34 152 24 S168 14 179 12 V52 H1Z" fill="url(#sparkRose)"/>
            <path d="M1 28 C20 18 34 34 54 30 S82 12 104 20 S132 34 152 24 S168 14 179 12" fill="none" stroke="#e59a7c" stroke-width="2" stroke-linecap="round"/>
          </svg>
        </article>
      </section>

      <!-- 图表与明细区：12 列网格布局，依次是品牌销售排行（占 7 列）、区域销售结构（占 5 列）、季度销售节奏（占 5 列）、品牌季度销量矩阵（占 7 列）和占满整行的品牌经营透视表。 -->
      <section class="charts-grid">
        <!-- 01 品牌销售排行：右上角三个按钮对应 metricOptions；点击调用 selectMetric 切换当前指标，进而由 watch 重新请求后端并重算图表。 -->
        <article class="glass-panel brand-panel">
          <div class="panel-head">
            <div>
              <span class="panel-index">01 / BRAND POWER</span>
              <h2>品牌销售排行</h2>
            </div>
            <!-- 指标切换按钮组：active 类标记当前 metric，按钮文字取自各选项的 label（销售额 / 销售量 / 预计提成）。 -->
            <div class="metric-switch">
              <button v-for="opt in metricOptions" :key="opt.value" :class="{ active: metric === opt.value }" @click="selectMetric(opt.value)">{{ opt.label }}</button>
            </div>
          </div>
          <!-- 图表舞台：刷新时加 dim 类降低透明度作为反馈；BaseChart 接收上方 brandOption 配置并自动处理尺寸与销毁。 -->
          <div class="chart-stage" :class="{ dim: refreshing }">
            <BaseChart :option="brandOption" height="286px" />
          </div>
          <div class="panel-note"><span class="dot-gold"></span>条形长度与右侧数值随所选指标变化；排行由后端按指标实时排序。</div>
        </article>

        <!-- 02 区域销售结构：左侧环形图中央叠加显示地区总数，右侧列表逐地区展示占比、销售额（亿元）和销售量（辆）。 -->
        <article class="glass-panel region-panel">
          <div class="panel-head">
            <div>
              <span class="panel-index">02 / REGIONAL MIX</span>
              <h2>区域销售结构</h2>
            </div>
            <span class="head-hint">按销售额</span>
          </div>
          <div class="region-body">
            <!-- 环形图区：图表读取 regionOption；donut-center 绝对定位叠在圆环中心，显示 overview.regionCount 和英文小字。 -->
            <div class="donut-wrap">
              <BaseChart :option="regionOption" height="244px" />
              <div class="donut-center"><span>区域市场</span><strong class="font-display">{{ overview.regionCount }}</strong><small>REGIONS</small></div>
            </div>
            <!-- 地区图例列表：颜色圆点与进度条宽度由 regionPalette 和 item.sharePercent 计算；底部小字显示销售额换算为亿元和销量千分位格式。 -->
            <div class="region-list">
              <div v-for="(item, index) in data.regions" :key="item.region" class="region-row">
                <span class="region-dot" :style="{ background: regionPalette[index % regionPalette.length], boxShadow: `0 0 12px ${regionPalette[index % regionPalette.length]}66` }"></span>
                <div class="region-info">
                  <div class="region-line"><strong>{{ item.region }}</strong><span>{{ item.sharePercent }}%</span></div>
                  <div class="region-bar"><i :style="{ width: item.sharePercent + '%', background: regionPalette[index % regionPalette.length] }"></i></div>
                  <small>¥{{ (Number(item.salesAmount) / 100000000).toFixed(2) }} 亿 · {{ Number(item.salesQuantity).toLocaleString('zh-CN') }} 辆</small>
                </div>
              </div>
            </div>
          </div>
        </article>

        <!-- 03 季度销售节奏：柱线组合图，金柱为销售量（左轴），青绿折线为销售额（右轴，单位亿元），由 quarterOption 驱动。 -->
        <article class="glass-panel trend-panel">
          <div class="panel-head">
            <div>
              <span class="panel-index">03 / QUARTERLY RHYTHM</span>
              <h2>季度销售节奏</h2>
            </div>
            <span class="head-hint">销量 × 销售额</span>
          </div>
          <BaseChart :option="quarterOption" height="286px" />
        </article>

        <!-- 04 品牌季度销量矩阵：按季度堆叠各品牌销售量的柱状图，由 matrixOption 驱动，悬停提示按品牌与季度匹配销量明细。 -->
        <article class="glass-panel matrix-panel">
          <div class="panel-head">
            <div>
              <span class="panel-index">04 / BRAND × QUARTER</span>
              <h2>品牌季度销量矩阵</h2>
            </div>
            <span class="head-hint">单位：辆</span>
          </div>
          <BaseChart :option="matrixOption" height="286px" />
        </article>

        <!-- 05 品牌经营透视：占满整行的数据表，每行一个品牌，列出排名、品牌与定位、质保、提成比例、销量、销售额、销售额占比与预计提成。 -->
        <article class="glass-panel model-panel">
          <div class="panel-head">
            <div>
              <span class="panel-index">05 / BRAND INTELLIGENCE</span>
              <h2>品牌经营透视</h2>
            </div>
            <span class="head-hint">提成为按车型类别规则测算的参考值</span>
          </div>
          <div class="model-table-wrap">
            <!-- 经营透视表：表体遍历 [...data.brands].sort(...)，即先复制数组再按销售额从高到低排序，
                 既不改动原数据顺序，也保证无论上方排行切到哪个指标，本表始终按销售额排名；:key 使用品牌 id。 -->
            <table class="model-table">
              <thead>
                <tr>
                  <th>排名</th><th>品牌</th><th>车型定位</th><th>质保政策</th><th>提成比例</th><th class="right">销售量（辆）</th><th class="right">销售额（元）</th><th>销售额占比</th><th class="right">预计提成（元）</th>
                </tr>
              </thead>
              <tbody>
                <!-- 表格行：排名 = index + 1 补成两位并给第一名加 top 金色徽章；品牌名前带专属色竖条；车型定位用浅金胶囊；数量、金额与占比各自用对应格式显示。 -->
                <tr v-for="(item, index) in [...data.brands].sort((a, b) => Number(b.salesAmount) - Number(a.salesAmount))" :key="item.brandId">
                  <td><span class="rank-badge" :class="{ top: index === 0 }">{{ String(index + 1).padStart(2, '0') }}</span></td>
                  <td><span class="brand-name-cell"><i :style="{ background: colorOfBrand(item.brandName, index) }"></i>{{ item.brandName }}</span></td>
                  <td><span class="soft-badge">{{ item.categoryName }}</span></td>
                  <td>{{ item.warrantyYears }} 年整车质保</td>
                  <td><b class="gold-num">{{ item.commissionRatePercent }}%</b></td>
                  <td class="right tabular-nums">{{ Number(item.salesQuantity).toLocaleString('zh-CN') }}</td>
                  <td class="right tabular-nums strong">{{ money(item.salesAmount) }}</td>
                  <!-- 销售额占比：进度条宽度绑定 sharePercent 百分比，右侧同时给出数字；颜色来自 colorOfBrand。 -->
                  <td>
                    <div class="share-cell"><div class="share-track"><i :style="{ width: item.sharePercent + '%', background: colorOfBrand(item.brandName, index) }"></i></div><span>{{ item.sharePercent }}%</span></div>
                  </td>
                  <td class="right tabular-nums gold-num">{{ money(item.estimatedCommission) }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </article>
      </section>
    </template>
  </div>
</template>

<style scoped>
/* 页面容器：顶部留白 38px，整体使用浅蓝白文字，进入时播放 fadeIn 淡入动画；深蓝背景由外层布局的 dark-mode 样式提供。 */
.dashboard {
  padding-top: 38px;
  color: #eef3fb;
  animation: fadeIn 0.45s ease both;
}
/* 顶部标题区：左右两端分布、底边对齐；左侧依次是金色英文眉题、大号主标题（第二行文字使用金色渐变裁切）与说明文字，右侧是操作按钮。 */
.dash-heading {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 28px;
  margin-bottom: 22px;
}
.dash-eyebrow {
  display: flex;
  align-items: center;
  gap: 9px;
  color: #d2ad70;
  font-family: var(--font-display);
  font-size: 10px;
  font-weight: 600;
  letter-spacing: 0.2em;
}
.dash-eyebrow span {
  width: 22px;
  height: 1px;
  background: linear-gradient(90deg, #e8c078, transparent);
}
.dash-heading h1 {
  margin: 13px 0 10px;
  font-family: var(--font-display);
  font-size: clamp(32px, 3.4vw, 46px);
  font-weight: 700;
  line-height: 1.15;
  letter-spacing: 0.015em;
  color: #f7f9fd;
}
.dash-heading h1 span {
  margin-left: 12px;
  background: linear-gradient(100deg, #fff1c4, #e3b86e 58%, #b27c47);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}
.dash-heading p {
  margin: 0;
  color: rgba(184, 200, 223, 0.56);
  font-size: 13px;
  letter-spacing: 0.02em;
}
/* 操作区：刷新、导出为半透明描边按钮（ghost-action），导入为金色渐变主按钮（gold-action）；悬停均轻微上浮，spinning 类让内部图标匀速旋转。 */
.dash-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  justify-content: flex-end;
  padding-bottom: 3px;
}
/* 两类操作按钮的共同基础：行内弹性盒居中、40px 高、12px 圆角、小号加粗文字且不换行；ghost 为深色透明底配浅色字，gold 为暖金渐变底配深棕字并带金色投影。 */
.ghost-action, .gold-action {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 40px;
  padding: 0 16px;
  border-radius: 12px;
  cursor: pointer;
  font-size: 12.5px;
  font-weight: 600;
  white-space: nowrap;
  transition: all 0.22s ease;
}
.ghost-action {
  color: #d9e3f2;
  border: 1px solid rgba(180, 201, 233, 0.16);
  background: rgba(255, 255, 255, 0.04);
}
.ghost-action:hover {
  border-color: rgba(232, 192, 120, 0.42);
  color: #ffe4a8;
  background: rgba(232, 192, 120, 0.07);
  transform: translateY(-1px);
}
.gold-action {
  color: #1f1608;
  border: 1px solid rgba(255, 233, 178, 0.42);
  background: linear-gradient(105deg, #f5dca3, #dfae62);
  box-shadow: 0 10px 24px rgba(201, 149, 77, 0.2);
}
.gold-action:hover {
  transform: translateY(-1px);
  filter: brightness(1.07);
  box-shadow: 0 14px 28px rgba(201, 149, 77, 0.3);
}
.spinning .el-icon { animation: spin 0.9s linear infinite; }

/* 数据洞察条：淡金色渐变底、细金边框的横向信息条；左侧标签带金色图标与右分隔线，中间洞察句自动换行，右侧更新时间不换行并在窄屏隐藏。 */
.insight-strip {
  display: flex;
  align-items: center;
  gap: 22px;
  padding: 12px 18px;
  margin-bottom: 18px;
  border-radius: 16px;
  background: linear-gradient(90deg, rgba(232, 192, 120, 0.08), rgba(255, 255, 255, 0.028) 38%, rgba(255, 255, 255, 0.02));
  border: 1px solid rgba(232, 192, 120, 0.12);
}
.insight-label {
  display: flex;
  align-items: center;
  gap: 9px;
  flex: none;
  padding-right: 20px;
  border-right: 1px solid rgba(255, 255, 255, 0.09);
}
.insight-label .spark {
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  color: #f1d391;
  background: rgba(232, 192, 120, 0.12);
}
.insight-label div { display: flex; flex-direction: column; gap: 2px; }
.insight-label small { font-size: 11.5px; font-weight: 650; color: #f0d9aa; }
.insight-label strong { font-family: var(--font-display); font-size: 8px; letter-spacing: 0.17em; color: rgba(232, 192, 120, 0.5); }
.insight-items {
  flex: 1;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 26px;
}
.insight-item {
  display: flex;
  align-items: center;
  gap: 7px;
  color: rgba(214, 225, 241, 0.76);
  font-size: 12px;
}
.insight-item i { width: 5px; height: 5px; border-radius: 50%; flex: none; }
.sync-time {
  display: flex;
  align-items: center;
  gap: 7px;
  color: rgba(169, 188, 214, 0.45);
  font-size: 10.5px;
  white-space: nowrap;
}
.live-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #5fd8b9;
  box-shadow: 0 0 0 3px rgba(95, 216, 185, 0.12);
  animation: pulseSoft 2s infinite;
}

/* KPI 网格：四列等宽卡片，间距 16px；每张卡片右上角的 ::before 会生成同色系柔光色斑（金/蓝/青/橙），作为背景装饰。 */
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}
/* 单张 KPI 卡片：深蓝渐变底、22px 大圆角、细边框与内高光；入场使用 fadeUp，第 2～4 张分别延迟 0.06s、0.12s、0.18s，悬停时上浮 4px 且边框泛金。 */
.kpi-card {
  position: relative;
  min-height: 166px;
  padding: 21px 22px 18px;
  border-radius: 22px;
  overflow: hidden;
  background: linear-gradient(148deg, rgba(21, 35, 58, 0.86), rgba(10, 19, 34, 0.9));
  border: 1px solid rgba(255, 255, 255, 0.075);
  box-shadow: 0 20px 42px rgba(0, 0, 0, 0.22), inset 0 1px 0 rgba(255, 255, 255, 0.055);
  transition: transform 0.25s ease, border-color 0.25s ease;
  animation: fadeUp 0.55s both;
}
.kpi-card:nth-child(2) { animation-delay: 0.06s; }
.kpi-card:nth-child(3) { animation-delay: 0.12s; }
.kpi-card:nth-child(4) { animation-delay: 0.18s; }
.kpi-card:hover { transform: translateY(-4px); border-color: rgba(232, 192, 120, 0.25); }
.kpi-card::before {
  content: "";
  position: absolute;
  width: 190px;
  height: 190px;
  right: -70px;
  top: -100px;
  border-radius: 50%;
  filter: blur(10px);
  opacity: 0.2;
  pointer-events: none;
}
.kpi-gold::before { background: radial-gradient(circle, #e8c078, transparent 68%); }
.kpi-blue::before { background: radial-gradient(circle, #6aa9e0, transparent 68%); }
.kpi-mint::before { background: radial-gradient(circle, #57cbb4, transparent 68%); }
.kpi-rose::before { background: radial-gradient(circle, #e59a7c, transparent 68%); }
.kpi-top { position: relative; z-index: 1; display: flex; align-items: center; justify-content: space-between; }
.kpi-label { color: rgba(204, 217, 236, 0.68); font-size: 12.5px; letter-spacing: 0.05em; }
.kpi-icon {
  width: 37px; height: 37px; display: grid; place-items: center; border-radius: 12px;
  background: rgba(255,255,255,.05); border: 1px solid rgba(255,255,255,.075);
}
.kpi-gold .kpi-icon { color: #f3d391; background: rgba(232,192,120,.11); }
.kpi-blue .kpi-icon { color: #8fc2fa; background: rgba(106,169,224,.11); }
.kpi-mint .kpi-icon { color: #77e0c9; background: rgba(87,203,180,.11); }
.kpi-rose .kpi-icon { color: #f1ac91; background: rgba(229,154,124,.11); }
/* KPI 主数字：大号展示字体并使用 clamp 随视口缩放，货币符号与单位用较小字号，按文字基线对齐。 */
.kpi-value {
  position: relative; z-index: 1;
  display: flex; align-items: baseline; gap: 6px;
  margin-top: 12px;
  font-family: var(--font-display);
  font-size: clamp(30px, 2.7vw, 40px);
  font-weight: 700;
  color: #f7f9fd;
  letter-spacing: 0.01em;
}
.kpi-value small { font-size: 19px; font-weight: 500; opacity: 0.78; }
.kpi-value em { font-style: normal; font-size: 13px; font-weight: 500; color: rgba(199,214,235,.56); margin-left: 3px; letter-spacing: 0.04em; }
.kpi-foot { position: relative; z-index: 1; margin-top: 10px; color: rgba(166,186,215,.5); font-size: 11px; letter-spacing: 0.01em; }
/* 右下角迷你折线：绝对定位于卡片底部右侧，半透明显示，pointer-events: none 不拦截鼠标；它是 SVG 中写死的装饰曲线，不代表真实趋势。 */
.kpi-spark { position: absolute; right: 0; bottom: 0; width: 52%; height: 50px; opacity: 0.72; pointer-events: none; }

/* 图表网格：12 列栅格，间距 16px；品牌排行与品牌矩阵各占 7 列，区域结构与季度节奏各占 5 列，经营透视表占满 12 列。 */
.charts-grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: 16px;
}
/* 玻璃质感面板：半透明深蓝渐变底、24px 圆角、细边框、内外两层高光与阴影；::before 在右上角叠加淡金色径向光斑，面板的直接子元素统一提到 z-index: 1。 */
.glass-panel {
  position: relative;
  min-width: 0;
  padding: 22px 24px 20px;
  border-radius: 24px;
  background: linear-gradient(150deg, rgba(18, 31, 52, 0.86), rgba(10, 18, 32, 0.9));
  border: 1px solid rgba(255, 255, 255, 0.075);
  box-shadow: 0 22px 50px rgba(0, 0, 0, 0.2), inset 0 1px 0 rgba(255, 255, 255, 0.05);
  overflow: hidden;
  animation: fadeUp 0.6s 0.14s both;
}
.glass-panel::before {
  content: "";
  position: absolute; inset: 0; pointer-events: none;
  background: radial-gradient(460px 180px at 100% 0%, rgba(232, 192, 120, 0.055), transparent 70%);
}
.glass-panel > * { position: relative; z-index: 1; }
.brand-panel { grid-column: span 7; }
.region-panel { grid-column: span 5; }
.trend-panel { grid-column: span 5; }
.matrix-panel { grid-column: span 7; }
.model-panel { grid-column: span 12; }
/* 面板头部：左侧是金色小号序号（如 01 / BRAND POWER）、标题与下方内容，右侧是提示文字或指标切换组；两端对齐并在窄屏改为纵向排列。 */
.panel-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; margin-bottom: 13px; }
.panel-index { display: block; margin-bottom: 6px; color: rgba(220, 176, 105, 0.66); font-family: var(--font-display); font-size: 9px; font-weight: 600; letter-spacing: 0.18em; }
.panel-head h2 { margin: 0; font-family: var(--font-display); font-size: 19px; font-weight: 650; letter-spacing: 0.035em; color: #f0f5fc; }
.head-hint { margin-top: 5px; color: rgba(169, 188, 214, 0.46); font-size: 10.5px; white-space: nowrap; }
/* 指标切换组：深色半透明胶囊内放三个按钮，默认透明底与灰蓝字；选中项使用金色渐变底、深色字和小投影，悬停其余按钮时文字变浅金。 */
.metric-switch { display: inline-flex; padding: 3px; border-radius: 10px; background: rgba(255, 255, 255, 0.045); border: 1px solid rgba(255, 255, 255, 0.065); }
.metric-switch button {
  border: 0; padding: 6px 11px; border-radius: 8px; background: transparent; color: rgba(191, 206, 228, 0.56); font-size: 11px; font-weight: 600; cursor: pointer; transition: all .2s ease;
}
.metric-switch button:hover { color: #f5e5c2; }
.metric-switch button.active { color: #22180a; background: linear-gradient(105deg, #f4d99e, #d9a65c); box-shadow: 0 4px 12px rgba(201,149,77,.25); }
.chart-stage { transition: opacity .25s ease; }
.chart-stage.dim { opacity: .38; }
.panel-note { display: flex; align-items: center; gap: 7px; margin-top: 6px; padding-top: 12px; border-top: 1px solid rgba(255,255,255,.06); color: rgba(171,190,216,.44); font-size: 10.5px; }
.dot-gold { width: 5px; height: 5px; border-radius: 50%; background: #e8c078; box-shadow: 0 0 8px rgba(232,192,120,.7); flex: none; }

/* 区域结构内容：纵向排列环形图与图例。环形图最大宽 270px 居中，中心用绝对定位叠加地区总数；图例两列网格，每行包含彩色圆点、地区名、占比、按占比设置宽度的进度条与销售额/销量小字。 */
.region-body { display: flex; flex-direction: column; }
.donut-wrap { position: relative; width: 100%; max-width: 270px; margin: 0 auto; }
.donut-center { position: absolute; left: 50%; top: 50%; transform: translate(-50%, -50%); display: flex; flex-direction: column; align-items: center; gap: 1px; pointer-events: none; }
.donut-center span { color: rgba(181,199,224,.55); font-size: 10px; letter-spacing: .08em; }
.donut-center strong { font-size: 30px; line-height: 1.1; color: #f6e3b8; }
.donut-center small { font-family: var(--font-display); font-size: 8px; letter-spacing: .18em; color: rgba(232,192,120,.5); }
.region-list { display: grid; grid-template-columns: 1fr 1fr; gap: 12px 20px; margin-top: 2px; }
.region-row { display: flex; gap: 9px; align-items: flex-start; min-width: 0; }
.region-dot { width: 7px; height: 7px; border-radius: 50%; margin-top: 5px; flex: none; }
.region-info { flex: 1; min-width: 0; }
.region-line { display: flex; justify-content: space-between; align-items: baseline; font-size: 12.5px; }
.region-line strong { color: #e9eff9; font-weight: 600; }
.region-line span { color: #f2d28e; font-family: var(--font-display); font-size: 12px; font-weight: 600; }
.region-bar { height: 3px; border-radius: 99px; background: rgba(255,255,255,.07); margin: 6px 0 5px; overflow: hidden; }
.region-bar i { display: block; height: 100%; border-radius: inherit; opacity: .9; }
.region-info small { display: block; color: rgba(164,185,214,.46); font-size: 9.5px; white-space: nowrap; }

/* 经营透视表：外层允许横向滚动，表格最小宽度 960px；表头为小号大写字并带圆角首尾列，单元格有细分隔线与悬停暖色底；排名徽章、品牌色条、定位胶囊、金色数字与占比进度条都定义在这里。 */
.model-table-wrap { overflow-x: auto; margin-top: 2px; }
.model-table { width: 100%; border-collapse: collapse; min-width: 960px; }
.model-table th {
  padding: 10px 14px; text-align: left; font-size: 10px; font-weight: 600; letter-spacing: .08em;
  color: rgba(165,185,214,.52); background: rgba(255,255,255,.03); border-bottom: 1px solid rgba(255,255,255,.07); white-space: nowrap;
}
.model-table th:first-child { border-radius: 10px 0 0 10px; }
.model-table th:last-child { border-radius: 0 10px 10px 0; }
.model-table td { padding: 13px 14px; border-bottom: 1px solid rgba(255,255,255,.052); color: rgba(218,228,243,.8); font-size: 12px; white-space: nowrap; }
.model-table tbody tr { transition: background .2s ease; }
.model-table tbody tr:hover { background: rgba(232,192,120,.045); }
.model-table tbody tr:last-child td { border-bottom: 0; }
.model-table .right { text-align: right; }
.rank-badge { display: inline-grid; place-items: center; width: 28px; height: 28px; border-radius: 9px; font-family: var(--font-display); font-size: 11px; color: rgba(189,206,229,.6); background: rgba(255,255,255,.05); }
.rank-badge.top { color: #271b09; background: linear-gradient(140deg, #ffe8aa, #cf984d); box-shadow: 0 6px 14px rgba(201,149,77,.25); }
.brand-name-cell { display: inline-flex; align-items: center; gap: 8px; color: #f2f6fc; font-weight: 650; font-size: 13px; }
.brand-name-cell i { width: 6px; height: 18px; border-radius: 99px; }
.soft-badge { display: inline-block; padding: 4px 9px; border-radius: 999px; background: rgba(232,192,120,.09); color: #e8ce9b; font-size: 10.5px; border: 1px solid rgba(232,192,120,.12); }
.gold-num { color: #f1d28f; font-weight: 600; }
.strong { color: #f1f5fc; font-weight: 600; }
.share-cell { display: flex; align-items: center; gap: 9px; min-width: 140px; }
.share-track { flex: 1; height: 4px; border-radius: 99px; background: rgba(255,255,255,.07); overflow: hidden; }
.share-track i { display: block; height: 100%; border-radius: inherit; }
.share-cell span { width: 54px; text-align: right; font-family: var(--font-display); font-size: 11px; color: #d8c18d; }

/* 加载失败与骨架屏：整页错误态居中显示警告图标、标题、原因和重试按钮，外框为淡金色虚线圆角；inline-warning 是已有旧数据时的橙色半透明提示条。骨架块是深色半透明占位，通过 shimmer 关键帧让一条高光从左向右重复扫过。 */
.dash-error {
  display: flex; flex-direction: column; align-items: center; justify-content: center; text-align: center;
  min-height: 420px; padding: 40px; border-radius: 24px;
  background: rgba(255,255,255,.025); border: 1px dashed rgba(232,192,120,.22);
}
.error-icon { width: 64px; height: 64px; display: grid; place-items: center; border-radius: 20px; color: #f0c985; background: rgba(232,192,120,.1); margin-bottom: 16px; }
.dash-error h3 { margin: 0 0 8px; font-family: var(--font-display); font-size: 21px; color: #f3f6fc; }
.dash-error p { margin: 0 0 20px; color: rgba(184,200,223,.6); font-size: 13px; }
.inline-warning { display: flex; align-items: center; gap: 8px; margin-bottom: 14px; padding: 10px 14px; border-radius: 12px; color: #ffd3a8; background: rgba(232,164,93,.11); border: 1px solid rgba(232,164,93,.2); font-size: 12.5px; }

.skeleton-kpis { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 16px; }
.skeleton-charts { display: grid; grid-template-columns: 7fr 5fr; gap: 16px; }
.skeleton-block {
  position: relative; overflow: hidden; height: 166px; border-radius: 22px;
  background: rgba(255,255,255,.04); border: 1px solid rgba(255,255,255,.055);
}
.skeleton-block.tall { height: 390px; border-radius: 24px; }
.skeleton-block::after {
  content: ""; position: absolute; inset: 0; transform: translateX(-100%);
  background: linear-gradient(90deg, transparent, rgba(255,255,255,.055), transparent);
  animation: shimmer 1.5s infinite;
}
@keyframes shimmer { 100% { transform: translateX(100%); } }

/* 响应式断点：≤1200px KPI 改两列并隐藏同步时间；≤980px 标题区改纵向、四个图表面板全部占满 12 列并隐藏洞察条左侧标签；≤620px KPI 单列、标题第二行块级显示、面板内边距收紧、区域图例改单列。 */
@media (max-width: 1200px) {
  .kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .sync-time { display: none; }
}
@media (max-width: 980px) {
  .dash-heading { flex-direction: column; align-items: flex-start; }
  .dash-actions { justify-content: flex-start; }
  .brand-panel, .region-panel, .trend-panel, .matrix-panel { grid-column: span 12; }
  .insight-label { display: none; }
  .insight-strip { padding: 12px 15px; }
}
@media (max-width: 620px) {
  .kpi-grid { grid-template-columns: 1fr; }
  .dash-heading h1 span { display: block; margin-left: 0; }
  .glass-panel { padding: 19px 16px 16px; }
  .panel-head { flex-direction: column; gap: 10px; }
  .region-list { grid-template-columns: 1fr; }
}
</style>
