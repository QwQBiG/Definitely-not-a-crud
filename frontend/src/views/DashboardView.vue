<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import BaseChart from '@/components/BaseChart.vue'
import AnimatedNumber from '@/components/AnimatedNumber.vue'
import { exportSales, statsApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()

const data = ref(null)
const loading = ref(true)
const refreshing = ref(false)
const exporting = ref(false)
const error = ref('')
const metric = ref('salesAmount')
const updatedAt = ref('')

const metricOptions = [
  { value: 'salesAmount', label: '销售额' },
  { value: 'salesQuantity', label: '销售量' },
  { value: 'estimatedCommission', label: '预计提成' }
]

const brandPalette = {
  红旗: '#e8c078',
  中华: '#e09362',
  昌河: '#6aa9e0',
  东风: '#57cbb4',
  吉利: '#a591ee'
}
const regionPalette = ['#e8c078', '#5ac8b0', '#6f9fe8', '#e18d68', '#a58ce8']
const fallbackPalette = ['#e8c078', '#57cbb4', '#6aa9e0', '#e09362', '#a591ee', '#e18d68']

const overview = computed(() => data.value?.overview || {})
const amountYi = computed(() => Number(overview.value.totalSalesAmount || 0) / 100000000)
const commissionYi = computed(() => Number(overview.value.estimatedCommission || 0) / 100000000)

const insights = computed(() => {
  if (!data.value) return []
  const salesLeader = [...data.value.brands].sort((a, b) => Number(b.salesAmount) - Number(a.salesAmount))[0]
  const regionLeader = data.value.regions[0]
  const quarterLeader = [...data.value.quarters].sort((a, b) => b.salesQuantity - a.salesQuantity)[0]
  return [
    salesLeader ? `${salesLeader.brandName}领跑销售额，占比 ${salesLeader.sharePercent}%` : '',
    regionLeader ? `${regionLeader.region}市场贡献最高，占总销售额 ${regionLeader.sharePercent}%` : '',
    quarterLeader ? `${quarterLeader.quarterLabel}销量最旺，达到 ${Number(quarterLeader.salesQuantity).toLocaleString('zh-CN')} 辆` : ''
  ].filter(Boolean)
})

function money(value) {
  return Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

function colorOfBrand(name, index = 0) {
  return brandPalette[name] || fallbackPalette[index % fallbackPalette.length]
}

function metricValue(stat) {
  if (metric.value === 'salesQuantity') return Number(stat.salesQuantity)
  if (metric.value === 'estimatedCommission') return Number(stat.estimatedCommission)
  return Number(stat.salesAmount)
}

function metricText(value) {
  if (metric.value === 'salesQuantity') return `${Number(value).toLocaleString('zh-CN')} 辆`
  if (metric.value === 'estimatedCommission') return `¥ ${(Number(value) / 100000000).toFixed(2)} 亿`
  return `¥ ${(Number(value) / 100000000).toFixed(2)} 亿`
}

function axisText(value) {
  if (metric.value === 'salesQuantity') {
    return value >= 1000 ? `${Math.round(value / 1000)}k` : value
  }
  return `${Math.round(value / 100000000)}亿`
}

const brandOption = computed(() => {
  const stats = data.value?.brands || []
  const values = stats.map(metricValue)
  return {
    animationDuration: 950,
    animationEasing: 'cubicOut',
    grid: { left: 74, right: 104, top: 10, bottom: 6 },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow', shadowStyle: { color: 'rgba(255,255,255,.035)' } },
      backgroundColor: 'rgba(9,17,31,.96)',
      borderColor: 'rgba(232,192,120,.28)',
      borderWidth: 1,
      padding: [12, 15],
      textStyle: { color: '#eff4fc', fontSize: 12.5 },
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
      type: 'value',
      splitNumber: 4,
      axisLabel: { color: 'rgba(176,194,221,.46)', fontSize: 10.5, formatter: axisText, fontFamily: 'Bahnschrift' },
      splitLine: { lineStyle: { color: 'rgba(255,255,255,.055)', type: 'dashed' } },
      axisLine: { show: false },
      axisTick: { show: false }
    },
    yAxis: {
      type: 'category',
      inverse: true,
      data: stats.map((item) => item.brandName),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#e2eaf6', fontSize: 13, fontWeight: 600, margin: 16 }
    },
    series: [
      {
        type: 'bar',
        barWidth: 18,
        showBackground: true,
        backgroundStyle: { color: 'rgba(255,255,255,.045)', borderRadius: 10 },
        data: values.map((value, index) => {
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

const regionOption = computed(() => {
  const regions = data.value?.regions || []
  return {
    animationDuration: 1000,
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
          name: item.region,
          value: Number(item.salesAmount),
          itemStyle: { color: regionPalette[index % regionPalette.length] }
        }))
      }
    ]
  }
})

const quarterOption = computed(() => {
  const quarters = data.value?.quarters || []
  return {
    animationDuration: 1000,
    grid: { left: 18, right: 24, top: 54, bottom: 8, containLabel: true },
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
      type: 'category',
      data: quarters.map((item) => item.quarterLabel),
      axisLine: { lineStyle: { color: 'rgba(255,255,255,.09)' } },
      axisTick: { show: false },
      axisLabel: { color: '#aebdd4', fontSize: 12, margin: 13 }
    },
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

const matrixOption = computed(() => {
  const matrix = data.value?.brandQuarterMatrix || []
  const brands = data.value?.brands || []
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
        const qLabel = params[0].axisValue
        const quarter = Number(qLabel.replace('季度', ''))
        let html = `<div style="min-width:190px"><div style="font-weight:700;margin-bottom:8px">${qLabel} · 品牌销量结构</div>`
        params.forEach((p) => {
          const item = matrix.find((m) => m.brandName === p.seriesName && m.quarter === quarter)
          if (!item) return
          html += `<div style="display:flex;align-items:center;justify-content:space-between;gap:22px;margin-top:4px"><span><i style="display:inline-block;width:7px;height:7px;border-radius:50%;background:${p.color};margin-right:7px"></i>${p.seriesName}</span><b>${Number(item.salesQuantity).toLocaleString('zh-CN')} 辆<small style="font-weight:400;color:#8fa3bf;margin-left:8px">¥${(Number(item.salesAmount) / 100000000).toFixed(2)}亿</small></b></div>`
        })
        return html + '</div>'
      }
    },
    xAxis: {
      type: 'category', data: quarterNames,
      axisLine: { lineStyle: { color: 'rgba(255,255,255,.09)' } }, axisTick: { show: false },
      axisLabel: { color: '#aebdd4', fontSize: 12, margin: 13 }
    },
    yAxis: {
      type: 'value', axisLabel: { color: 'rgba(176,194,221,.44)', fontFamily: 'Bahnschrift', fontSize: 10.5 },
      splitLine: { lineStyle: { color: 'rgba(255,255,255,.055)', type: 'dashed' } }
    },
    series: order.map((name, index) => ({
      name, type: 'bar', stack: 'sales', barWidth: 34,
      itemStyle: { color: colorOfBrand(name, index), borderRadius: [2, 2, 0, 0] },
      emphasis: { focus: 'series', itemStyle: { shadowBlur: 16, shadowColor: colorOfBrand(name, index) } },
      data: [1, 2, 3, 4].map((q) => {
        const item = matrix.find((m) => m.brandName === name && m.quarter === q)
        return item ? Number(item.salesQuantity) : 0
      })
    }))
  }
})

async function loadDashboard(initial = false) {
  if (initial) loading.value = true
  else refreshing.value = true
  try {
    const result = await statsApi.dashboard({ sortBy: metric.value, order: 'desc' })
    data.value = result
    error.value = ''
    updatedAt.value = new Date().toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', second: '2-digit' })
  } catch (err) {
    if (initial) data.value = null
    error.value = err.message || '统计数据加载失败'
  } finally {
    loading.value = false
    refreshing.value = false
  }
}

function selectMetric(value) {
  if (metric.value === value) return
  metric.value = value
}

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

watch(metric, () => loadDashboard(false))
onMounted(() => loadDashboard(true))
</script>

<template>
  <div class="dashboard">
    <section class="dash-heading">
      <div>
        <div class="dash-eyebrow"><span></span> EXECUTIVE COCKPIT · ANNUAL OVERVIEW</div>
        <h1>全年销售<span>数据驾驶舱</span></h1>
        <p v-if="data">基于 {{ overview.recordCount }} 条地区 × 季度 × 品牌汇总记录实时计算，金额按成交单价快照精确汇总。</p>
        <p v-else>正在连接销售数据服务…</p>
      </div>
      <div class="dash-actions">
        <button class="ghost-action" :class="{ spinning: refreshing }" @click="loadDashboard(false)">
          <el-icon :size="16"><Refresh /></el-icon><span>刷新数据</span>
        </button>
        <button class="ghost-action" :class="{ spinning: exporting }" @click="doExport">
          <el-icon :size="16"><Download /></el-icon><span>{{ exporting ? '导出中…' : '导出 Excel' }}</span>
        </button>
        <button v-if="auth.isAdmin" class="gold-action" @click="router.push('/import')">
          <el-icon :size="16"><UploadFilled /></el-icon><span>导入数据</span>
        </button>
      </div>
    </section>

    <template v-if="loading">
      <div class="skeleton-kpis">
        <div v-for="i in 4" :key="i" class="skeleton-block"></div>
      </div>
      <div class="skeleton-charts">
        <div class="skeleton-block tall"></div>
        <div class="skeleton-block tall"></div>
      </div>
    </template>

    <div v-else-if="error && !data" class="dash-error">
      <div class="error-icon"><el-icon :size="30"><Warning /></el-icon></div>
      <h3>暂时无法读取驾驶舱数据</h3>
      <p>{{ error }}</p>
      <button class="gold-action" @click="loadDashboard(true)"><el-icon><Refresh /></el-icon>重新加载</button>
    </div>

    <template v-else-if="data">
      <div v-if="error" class="inline-warning"><el-icon><WarningFilled /></el-icon>{{ error }}，当前显示上一次成功获取的数据。</div>

      <div class="insight-strip">
        <div class="insight-label"><span class="spark"><el-icon><MagicStick /></el-icon></span><div><small>数据洞察</small><strong>INSIGHTS</strong></div></div>
        <div class="insight-items">
          <div v-for="(item, index) in insights" :key="index" class="insight-item">
            <i :style="{ background: regionPalette[index] }"></i><span>{{ item }}</span>
          </div>
        </div>
        <div class="sync-time"><span class="live-dot"></span>更新于 {{ updatedAt }}</div>
      </div>

      <section class="kpi-grid">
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

      <section class="charts-grid">
        <article class="glass-panel brand-panel">
          <div class="panel-head">
            <div>
              <span class="panel-index">01 / BRAND POWER</span>
              <h2>品牌销售排行</h2>
            </div>
            <div class="metric-switch">
              <button v-for="opt in metricOptions" :key="opt.value" :class="{ active: metric === opt.value }" @click="selectMetric(opt.value)">{{ opt.label }}</button>
            </div>
          </div>
          <div class="chart-stage" :class="{ dim: refreshing }">
            <BaseChart :option="brandOption" height="286px" />
          </div>
          <div class="panel-note"><span class="dot-gold"></span>条形长度与右侧数值随所选指标变化；排行由后端按指标实时排序。</div>
        </article>

        <article class="glass-panel region-panel">
          <div class="panel-head">
            <div>
              <span class="panel-index">02 / REGIONAL MIX</span>
              <h2>区域销售结构</h2>
            </div>
            <span class="head-hint">按销售额</span>
          </div>
          <div class="region-body">
            <div class="donut-wrap">
              <BaseChart :option="regionOption" height="244px" />
              <div class="donut-center"><span>区域市场</span><strong class="font-display">{{ overview.regionCount }}</strong><small>REGIONS</small></div>
            </div>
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

        <article class="glass-panel model-panel">
          <div class="panel-head">
            <div>
              <span class="panel-index">05 / BRAND INTELLIGENCE</span>
              <h2>品牌经营透视</h2>
            </div>
            <span class="head-hint">提成为按车型类别规则测算的参考值</span>
          </div>
          <div class="model-table-wrap">
            <table class="model-table">
              <thead>
                <tr>
                  <th>排名</th><th>品牌</th><th>车型定位</th><th>质保政策</th><th>提成比例</th><th class="right">销售量（辆）</th><th class="right">销售额（元）</th><th>销售额占比</th><th class="right">预计提成（元）</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(item, index) in [...data.brands].sort((a, b) => Number(b.salesAmount) - Number(a.salesAmount))" :key="item.brandId">
                  <td><span class="rank-badge" :class="{ top: index === 0 }">{{ String(index + 1).padStart(2, '0') }}</span></td>
                  <td><span class="brand-name-cell"><i :style="{ background: colorOfBrand(item.brandName, index) }"></i>{{ item.brandName }}</span></td>
                  <td><span class="soft-badge">{{ item.categoryName }}</span></td>
                  <td>{{ item.warrantyYears }} 年整车质保</td>
                  <td><b class="gold-num">{{ item.commissionRatePercent }}%</b></td>
                  <td class="right tabular-nums">{{ Number(item.salesQuantity).toLocaleString('zh-CN') }}</td>
                  <td class="right tabular-nums strong">{{ money(item.salesAmount) }}</td>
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
.dashboard {
  padding-top: 38px;
  color: #eef3fb;
  animation: fadeIn 0.45s ease both;
}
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
.dash-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  justify-content: flex-end;
  padding-bottom: 3px;
}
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

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}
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
.kpi-spark { position: absolute; right: 0; bottom: 0; width: 52%; height: 50px; opacity: 0.72; pointer-events: none; }

.charts-grid {
  display: grid;
  grid-template-columns: repeat(12, minmax(0, 1fr));
  gap: 16px;
}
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
.panel-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; margin-bottom: 13px; }
.panel-index { display: block; margin-bottom: 6px; color: rgba(220, 176, 105, 0.66); font-family: var(--font-display); font-size: 9px; font-weight: 600; letter-spacing: 0.18em; }
.panel-head h2 { margin: 0; font-family: var(--font-display); font-size: 19px; font-weight: 650; letter-spacing: 0.035em; color: #f0f5fc; }
.head-hint { margin-top: 5px; color: rgba(169, 188, 214, 0.46); font-size: 10.5px; white-space: nowrap; }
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
