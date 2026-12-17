<script setup>
// 销售记录页面：按地区、品牌、季度、销售量范围分页查询销售汇总，支持排序、导出 Excel、新增、编辑，管理员还可删除。
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
// brandApi 用来加载品牌下拉选项；salesApi 封装销售记录的分页查询与增删改；exportSales 负责触发 Excel 下载。
import { brandApi, exportSales, salesApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

// 登录状态仓库：模板根据 auth.isAdmin 决定是否显示删除按钮。
const auth = useAuthStore()
// 表格是否正在加载；传给 el-table 的 v-loading，为 true 时显示加载遮罩。
const loading = ref(false)
// 是否正在导出；为 true 时导出按钮显示 loading，同时阻止重复点击。
const exporting = ref(false)
// 当前页的销售记录数组（接口返回的 items）。
const rows = ref([])
// 当前筛选条件下符合条件的记录总数（接口返回的 total），供分页组件与“筛选结果 N 条”使用。
const total = ref(0)
// 全部品牌列表，用于筛选下拉框以及新增/编辑弹窗里的品牌选择。
const brands = ref([])
// el-table 实例引用；重置筛选时调用 clearSort() 清除表头的排序箭头。
const tableRef = ref(null)

// 筛选条件（响应式对象，模板 v-model 直接绑定）：
// region 地区关键字；brandId 品牌 id；quarter 季度（1～4）；
// minQuantity / maxQuantity 销售量下限与上限，null 表示不限制。
const filters = reactive({
  region: '',
  brandId: null,
  quarter: null,
  minQuantity: null,
  maxQuantity: null
})
// 分页参数：page 当前页码从 1 开始；pageSize 每页条数默认 10。
const pager = reactive({ page: 1, pageSize: 10 })
// 排序参数：sortBy 为后端排序字段名，默认按记录编号；sortOrder 为 asc 升序 / desc 降序，与后端接口约定一致。
const sorter = reactive({ sortBy: 'recordNo', sortOrder: 'asc' })

// 地区下拉的预设选项；模板开启 allow-create，所以用户也可以直接输入新的地区名。
const regionOptions = ['北京', '上海', '南昌', '深圳']
// 季度下拉的固定选项。
const quarterOptions = [1, 2, 3, 4]

// 品牌名称 → 标记颜色的展示字典，让同一品牌在筛选下拉和表格里显示同一种圆点/色条颜色。
const brandColors = {
  红旗: '#c9954d',
  中华: '#d77f54',
  昌河: '#5a93cb',
  东风: '#249f8d',
 吉利: '#8871d8'
}

// 取品牌标记色：入参是品牌名称，返回十六进制颜色；字典里没有的品牌返回中性的棕灰色。
function brandColor(name) {
  return brandColors[name] || '#9a7d54'
}

// 金额格式化：把数值或数字字符串转成保留两位小数、带千分位的字符串；空值按 0 处理。
function money(value) {
  return Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

// 把当前筛选、分页、排序状态组装成 GET /sales 的查询参数对象并返回（不修改原状态）。
function buildParams() {
  const params = {
    page: pager.page,
    pageSize: pager.pageSize,
    sortBy: sorter.sortBy,
    sortOrder: sorter.sortOrder
  }
  // 地区先去掉首尾空格，有内容才作为查询条件，避免提交无意义的空字符串。
  if (filters.region && filters.region.trim()) params.region = filters.region.trim()
  // 品牌与季度用真值判断：null / '' 表示不限，不传给后端。
  if (filters.brandId) params.brandId = filters.brandId
  if (filters.quarter) params.quarter = filters.quarter
  // 销售量上下限允许为 0，所以不能用真值判断；只要不是 null / undefined / 空字符串就提交。
  if (filters.minQuantity !== null && filters.minQuantity !== undefined && filters.minQuantity !== '') params.minQuantity = filters.minQuantity
  if (filters.maxQuantity !== null && filters.maxQuantity !== undefined && filters.maxQuantity !== '') params.maxQuantity = filters.maxQuantity
  return params
}

// 加载当前页销售记录：无入参、无返回值，更新 rows、total、loading，必要时自动修正页码。
async function load() {
  loading.value = true
  try {
    const data = await salesApi.list(buildParams())
    rows.value = data.items
    total.value = Number(data.total)
    // 删除最后一页的唯一记录后，自动回到上一页。
    if (rows.value.length === 0 && pager.page > 1) {
      pager.page -= 1
      await load()
    }
  } catch (error) {
    ElMessage.error(error.message || '销售记录加载失败')
  } finally {
    // 请求结束（无论成功失败）都关闭表格加载态。
    loading.value = false
  }
}

// 加载全部品牌，供筛选和表单下拉使用；失败只弹出提示，不影响主表格继续显示。
async function loadBrands() {
  try {
    brands.value = await brandApi.list()
  } catch (error) {
    ElMessage.error(error.message || '品牌列表加载失败')
  }
}

// 点击“查询”或在下拉框中选择后触发：先检查销售量范围是否合法，再把页码重置到第 1 页并请求数据。
// 重置页码是因为筛选条件变了，原来的页码可能已经超出新的结果页数。
function search() {
  if (filters.minQuantity != null && filters.maxQuantity != null && filters.minQuantity > filters.maxQuantity) {
    ElMessage.warning('最小销售量不能大于最大销售量')
    return
  }
  pager.page = 1
  load()
}

// 重置全部筛选条件与排序：表单恢复默认、页码回到 1、清除表头排序状态，然后重新加载第 1 页。
function resetFilters() {
  filters.region = ''
  filters.brandId = null
  filters.quarter = null
  filters.minQuantity = null
  filters.maxQuantity = null
  pager.page = 1
  sorter.sortBy = 'recordNo'
  sorter.sortOrder = 'asc'
  tableRef.value?.clearSort()
  load()
}

// 表格排序变化时由 el-table 的 sort-change 事件调用：入参是 { prop: 排序字段, order: 'ascending' | 'descending' | null }。
// 列上设置的是 sortable="custom"，表示不在浏览器本地排序，而是把排序字段和方向交给后端重新查询。
function onSortChange({ prop, order }) {
  if (!order) {
    // 用户取消排序时回到默认的“编号升序”。
    sorter.sortBy = 'recordNo'
    sorter.sortOrder = 'asc'
  } else {
    // 把 Element Plus 的 ascending / descending 映射为后端认识的 asc / desc。
    sorter.sortBy = prop
    sorter.sortOrder = order === 'descending' ? 'desc' : 'asc'
  }
  // 排序改变后回到第 1 页，再从后端取新顺序的数据。
  pager.page = 1
  load()
}

// 分页组件的页码变化回调：入参为新的页码，更新状态后加载对应页。
function onPageChange(page) {
  pager.page = page
  load()
}

// 每页条数变化回调：更新 pageSize 并把页码重置回第 1 页，避免停留在不存在的页码。
function onSizeChange(size) {
  pager.pageSize = size
  pager.page = 1
  load()
}

/* ------------------------------ 新增 / 编辑 ------------------------------ */
// 以下状态与函数只服务于新增/编辑弹窗。
// dialogVisible 弹窗显隐；saving 是否正在提交；formRef 表单组件引用；editingRow 正在编辑的记录，null 表示新增。
const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref(null)
const editingRow = ref(null)
// 弹窗表单数据（响应式对象）：recordNo 记录编号（新增可留空由后端生成，编辑时只读）；
// region 销售地区；quarter 季度；brandId 品牌 id；salesQuantity 销售量（正整数）。
const form = reactive({
  recordNo: '',
  region: '',
  quarter: null,
  brandId: null,
  salesQuantity: null
})

// 是否处于编辑模式：editingRow 有值为 true，决定弹窗标题、按钮文字以及提交时调用更新还是新增接口。
const isEdit = computed(() => Boolean(editingRow.value))
// 弹窗表单的必填校验规则，键名与 form 字段对应，trigger 指定在值改变或失焦时校验。
const rules = {
  region: [{ required: true, message: '请选择或输入销售地区', trigger: 'change' }],
  quarter: [{ required: true, message: '请选择季度', trigger: 'change' }],
  brandId: [{ required: true, message: '请选择品牌', trigger: 'change' }],
  salesQuantity: [{ required: true, message: '请输入销售量', trigger: 'blur' }]
}

// 根据 form.brandId 在品牌列表中找出完整品牌对象，找不到时为 null。模板和下面的价格计算都依赖它。
const selectedBrand = computed(() => brands.value.find((item) => item.id === form.brandId) || null)
// 成交单价预览：没有选品牌时为 0；
// 编辑旧记录且品牌没有更换时，沿用该记录原来的成交单价（价格快照）；
// 新增记录或更换了品牌时，取所选品牌当前的指导价。这里只用于界面展示，实际单价以后端计算结果为准。
const previewPrice = computed(() => {
  if (!selectedBrand.value) return 0
  if (editingRow.value && editingRow.value.brandId === form.brandId) {
    return Number(editingRow.value.unitPrice)
  }
  return Number(selectedBrand.value.unitPrice)
})
// 预计销售额 = 预计成交单价 × 销售量；销售量未填时按 0 处理，避免出现 NaN。
const previewAmount = computed(() => previewPrice.value * Number(form.salesQuantity || 0))

// 清空表单到新增默认值，并清除上一次遗留的校验提示。
function resetForm() {
  form.recordNo = ''
  form.region = ''
  form.quarter = null
  form.brandId = null
  form.salesQuantity = null
  formRef.value?.clearValidate()
}

// 打开新增弹窗：editingRow 置空表示新增模式，重置表单后显示弹窗。
function openCreate() {
  editingRow.value = null
  resetForm()
  dialogVisible.value = true
}

// 打开编辑弹窗：入参 row 是表格当前行。记录该行引用供提交时取 id，
// 并把各字段复制进表单；编辑时编号输入框只读，价格与销售额会根据品牌与数量实时预览。
function openEdit(row) {
  editingRow.value = row
  form.recordNo = row.recordNo
  form.region = row.region
  form.quarter = row.quarter
  form.brandId = row.brandId
  form.salesQuantity = row.salesQuantity
  dialogVisible.value = true
  formRef.value?.clearValidate()
}

// 保存表单：先做必填校验，再补充“销售量必须是大于 0 的整数”的业务校验；
// 校验全部通过后按 isEdit 决定调用更新或新增接口，成功则关闭弹窗并刷新当前列表。
async function save() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  if (!Number.isInteger(form.salesQuantity) || form.salesQuantity <= 0) {
    ElMessage.warning('销售量必须是大于 0 的整数')
    return
  }
  saving.value = true
  // 组装请求体：编号与地区去掉首尾空格（编号为空时提交空字符串，由后端自动生成新编号），其余字段原样提交。
  const payload = {
    recordNo: form.recordNo ? form.recordNo.trim() : '',
    region: form.region.trim(),
    quarter: form.quarter,
    brandId: form.brandId,
    salesQuantity: form.salesQuantity
  }
  try {
    if (isEdit.value) {
      // 编辑：用 editingRow 的 id 更新原记录。
      await salesApi.update(editingRow.value.id, payload)
      ElMessage.success('销售记录已更新')
    } else {
      // 新增：后端创建后返回带正式编号的完整记录，用它拼出成功提示。
      const created = await salesApi.create(payload)
      ElMessage.success(`销售记录 ${created.recordNo} 已创建`)
    }
    // 成功后关闭弹窗并重新加载当前页；如果记录被改到别的筛选条件之外，列表会按当前条件刷新。
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

// 删除销售记录：入参 row 是表格行。先用确认框让用户确认（取消会让 Promise reject 并直接返回），
// 确认后调用删除接口，成功后提示并重新加载当前页；load() 内会在末页被删空时自动回到上一页。
async function remove(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除编号 ${row.recordNo} 的销售记录吗？删除后销售额与统计结果会立即重新计算。`,
      '删除确认',
      { confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await salesApi.remove(row.id)
    ElMessage.success('销售记录已删除')
    await load()
  } catch (error) {
    ElMessage.error(error.message || '删除失败')
  }
}

// 导出 Excel：exporting 防止连续点击产生多次下载；exportSales() 内部生成文件并触发浏览器下载。
// 成功、失败都给消息提示，finally 中恢复按钮状态。
async function doExport() {
  if (exporting.value) return
  exporting.value = true
  try {
    await exportSales()
    ElMessage.success('Excel 已导出')
  } catch (error) {
    ElMessage.error(error.message || '导出失败')
  } finally {
    exporting.value = false
  }
}

// 页面挂载后并行执行两个互不依赖的请求：加载品牌列表、加载第一页销售记录。
// Promise.all 会等待两者都完成后才结束；两个函数内部已各自捕获错误，因此不会出现未处理的拒绝。
onMounted(async () => {
  await Promise.all([loadBrands(), load()])
})
</script>

<template>
  <!-- 页面根容器：沿用全局 .page 的顶部间距，并加 sales-page 作为本页标记类。 -->
  <div class="page sales-page">
    <!-- 页头：左侧是英文眉题、主标题和业务说明；右侧是“导出 Excel”和“新增销售记录”两个操作按钮。 -->
    <header class="page-head">
      <div>
        <div class="eyebrow"><span></span>SALES RECORDS</div>
        <h1>销售记录</h1>
        <p>维护每一个地区、季度与品牌的销量汇总，成交单价由系统按规则生成快照。</p>
      </div>
      <div class="head-actions">
        <!-- 导出按钮：loading 跟随 exporting，点击 doExport 下载当前销售数据工作簿。 -->
        <el-button :loading="exporting" @click="doExport"><el-icon><Download /></el-icon><span>导出 Excel</span></el-button>
        <!-- 新增按钮：点击 openCreate 清空表单并打开新增弹窗。 -->
        <el-button type="primary" @click="openCreate"><el-icon><Plus /></el-icon><span>新增销售记录</span></el-button>
      </div>
    </header>

    <!-- 筛选区：头部说明“所有条件同时满足”和当前结果总数；下方是横向排列的筛选表单与查询/重置按钮。 -->
    <section class="filter-card">
      <div class="filter-head">
        <div class="filter-title"><span class="filter-icon"><el-icon><Filter /></el-icon></span><div><strong>多关键字筛选</strong><small>所有条件可自由组合，多个条件之间为“同时满足”</small></div></div>
        <div class="result-chip">筛选结果 <b>{{ total }}</b> 条</div>
      </div>
      <div class="filter-grid">
        <!-- 地区：可下拉选择预设地区，也可直接输入后回车查询（filterable + allow-create）。 -->
        <div class="filter-item">
          <label>销售地区</label>
          <el-select v-model="filters.region" placeholder="全部地区" clearable filterable allow-create default-first-option @keyup.enter="search">
            <el-option v-for="item in regionOptions" :key="item" :label="item" :value="item" />
          </el-select>
        </div>
        <!-- 品牌：选项来自 brands，选择后立即触发 search；每个选项前用品牌色圆点作标记。 -->
        <div class="filter-item">
          <label>汽车品牌</label>
          <el-select v-model="filters.brandId" placeholder="全部品牌" clearable @change="search">
            <el-option v-for="item in brands" :key="item.id" :label="item.brandName" :value="item.id">
              <span class="brand-option"><i :style="{ background: brandColor(item.brandName) }"></i>{{ item.brandName }}<small>{{ item.categoryName }}</small></span>
            </el-option>
          </el-select>
        </div>
        <!-- 季度：选择 1～4 季度后立即查询，“全部季度”由 clearable 清除后触发查询。 -->
        <div class="filter-item">
          <label>季度</label>
          <el-select v-model="filters.quarter" placeholder="全部季度" clearable @change="search">
            <el-option v-for="q in quarterOptions" :key="q" :label="`${q}季度`" :value="q" />
          </el-select>
        </div>
        <!-- 销售量范围：最小值与最大值两个数字输入框，都不带步进按钮；回车也会触发查询。 -->
        <div class="filter-item range-item">
          <label>销售量范围（辆）</label>
          <div class="range-inputs">
            <el-input-number v-model="filters.minQuantity" :min="0" :max="10000000" :controls="false" placeholder="最小" @keyup.enter="search" />
            <span>—</span>
            <el-input-number v-model="filters.maxQuantity" :min="0" :max="10000000" :controls="false" placeholder="最大" @keyup.enter="search" />
          </div>
        </div>
        <!-- 查询按钮把页码重置到第 1 页再请求；重置按钮恢复全部默认筛选、排序并重新加载。 -->
        <div class="filter-actions">
          <el-button type="primary" @click="search"><el-icon><Search /></el-icon><span>查询</span></el-button>
          <el-button @click="resetFilters"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
        </div>
      </div>
    </section>

    <!-- 表格卡片：头部是标题、排序提示与实时数据图例，主体是销售记录表格和分页条。 -->
    <section class="table-card">
      <div class="table-card-head">
        <div><strong>销量明细</strong><small>点击列标题可按该字段排序</small></div>
        <div class="legend-hint"><span class="dot"></span> 当前为数据库实时数据</div>
      </div>
      <!-- 数据表格：v-loading 绑定 loading；:data 绑定当前页 rows；sort-change 由 onSortChange 处理后端排序。
           default-sort 只设置初始排序箭头与首次排序状态；列上的 sortable="custom" 表示排序交给后端。
           element-loading-text 是加载遮罩上显示的提示文字。 -->
      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="rows"
        style="width: 100%"
        @sort-change="onSortChange"
        :default-sort="{ prop: 'recordNo', order: 'ascending' }"
        element-loading-text="正在读取销售记录…"
      >
        <!-- 编号、地区、季度三列：单元格通过作用域插槽拿到当前行 row，再用各自的样式类展示。 -->
        <el-table-column prop="recordNo" label="编号" width="96" sortable="custom">
          <template #default="{ row }"><span class="record-no">{{ row.recordNo }}</span></template>
        </el-table-column>
        <el-table-column prop="region" label="地区" min-width="92" sortable="custom">
          <template #default="{ row }"><span class="region-cell">{{ row.region }}</span></template>
        </el-table-column>
        <el-table-column prop="quarter" label="季度" width="96" sortable="custom">
          <template #default="{ row }"><span class="quarter-pill">{{ row.quarterLabel }}</span></template>
        </el-table-column>
        <!-- 品牌列：色条颜色来自 brandColor；类别标签由 categoryCode 的嵌套三元表达式映射为中文名称。 -->
        <el-table-column prop="brandName" label="品牌" min-width="132" sortable="custom">
          <template #default="{ row }">
            <span class="brand-cell"><i :style="{ background: brandColor(row.brandName) }"></i><b>{{ row.brandName }}</b><el-tag size="small" effect="plain" class="cat-tag">{{ row.categoryCode === 'LUXURY' ? '豪华型' : row.categoryCode === 'FAMILY' ? '家用型' : '经济型' }}</el-tag></span>
          </template>
        </el-table-column>
        <!-- 三个数值列：销售量只在本地加千分位；单价与销售额通过 money() 保留两位小数；
             它们都靠右对齐并使用等宽数字，方便纵向比较大小。 -->
        <el-table-column prop="salesQuantity" label="销售量（辆）" width="142" align="right" sortable="custom">
          <template #default="{ row }"><span class="tabular-nums qty">{{ Number(row.salesQuantity).toLocaleString('zh-CN') }}</span></template>
        </el-table-column>
        <el-table-column prop="unitPrice" label="成交单价（元）" width="154" align="right" sortable="custom">
          <template #default="{ row }"><span class="tabular-nums muted-num">{{ money(row.unitPrice) }}</span></template>
        </el-table-column>
        <el-table-column prop="salesAmount" label="销售额（元）" width="172" align="right" sortable="custom">
          <template #default="{ row }"><span class="tabular-nums amount">{{ money(row.salesAmount) }}</span></template>
        </el-table-column>
        <!-- 操作列：固定在表格右侧，编辑按钮始终显示；删除按钮只对管理员（auth.isAdmin）渲染。 -->
        <el-table-column label="操作" width="132" fixed="right" align="right">
          <template #default="{ row }">
            <button class="row-action edit" title="编辑记录" @click="openEdit(row)"><el-icon><EditPen /></el-icon><span>编辑</span></button>
            <button v-if="auth.isAdmin" class="row-action delete" title="删除记录" @click="remove(row)"><el-icon><Delete /></el-icon></button>
          </template>
        </el-table-column>
        <!-- 空状态插槽：当前页没有任何记录时，用图标、标题和操作建议替代默认的“暂无数据”。 -->
        <template #empty>
          <div class="empty-state">
            <div class="empty-icon"><el-icon :size="28"><Search /></el-icon></div>
            <strong>没有找到匹配的销售记录</strong>
            <span>试试减少筛选条件，或者新增一条销售记录。</span>
          </div>
        </template>
      </el-table>
      <!-- 分页条：左侧汇总总条数与当前页码（总页数用 Math.ceil(total / pageSize) 计算，至少显示 1 页）；
           右侧分页组件支持切换每页条数、上一页/下一页、点击页码与输入页码跳转。 -->
      <div class="pager-row">
        <span>共 <b>{{ total }}</b> 条记录 · 第 {{ pager.page }} / {{ Math.max(1, Math.ceil(total / pager.pageSize)) }} 页</span>
        <!-- 分页组件：current-change 与 size-change 分别交给 onPageChange、onSizeChange 更新状态并重新请求。 -->
        <el-pagination
          background
          layout="sizes, prev, pager, next, jumper"
          :total="total"
          :current-page="pager.page"
          :page-size="pager.pageSize"
          :page-sizes="[10, 15, 20, 50]"
          @current-change="onPageChange"
          @size-change="onSizeChange"
        />
      </div>
    </section>

    <!-- 新增/编辑弹窗：标题根据 isEdit 切换；不允许点击遮罩关闭，关闭时销毁内部表单内容。 -->
    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑销售记录' : '新增销售记录'" width="560px" :close-on-click-modal="false" destroy-on-close>
      <!-- 顶部提示条：编辑时说明单价快照规则；新增时说明单价取自品牌指导价、编号可留空自动生成。 -->
      <div class="dialog-tip">
        <el-icon><InfoFilled /></el-icon>
        <span>{{ isEdit ? '同一品牌继续沿用原成交单价快照；更换品牌或新增时采用该品牌当前指导价。' : '成交单价自动取所选品牌的当前指导价，编号留空时系统生成下一个三位编号。' }}</span>
      </div>
      <!-- 表单：ref 供保存前校验，submit.prevent 拦截原生提交并统一调用 save。 -->
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="save">
        <!-- 第一行：记录编号（编辑时禁用不可改）与季度下拉。 -->
        <div class="form-row">
          <el-form-item label="记录编号" class="grow">
            <el-input v-model="form.recordNo" :disabled="isEdit" placeholder="留空自动生成，例如 081" maxlength="20" />
          </el-form-item>
          <el-form-item label="季度" class="quarter-field" prop="quarter">
            <el-select v-model="form.quarter" placeholder="请选择">
              <el-option v-for="q in quarterOptions" :key="q" :label="`${q}季度`" :value="q" />
            </el-select>
          </el-form-item>
        </div>
        <!-- 第二行：销售地区可筛选也可直接输入；汽车品牌从已加载的 brands 中选择，绑定的值是品牌 id。 -->
        <div class="form-row">
          <el-form-item label="销售地区" class="grow" prop="region">
            <el-select v-model="form.region" placeholder="选择或直接输入地区" filterable allow-create default-first-option>
              <el-option v-for="item in regionOptions" :key="item" :label="item" :value="item" />
            </el-select>
          </el-form-item>
          <el-form-item label="汽车品牌" class="grow" prop="brandId">
            <el-select v-model="form.brandId" placeholder="请选择品牌">
              <el-option v-for="item in brands" :key="item.id" :label="`${item.brandName} · ${item.categoryName}`" :value="item.id" />
            </el-select>
          </el-form-item>
        </div>
        <!-- 销售量：数字输入框限制 1～10000000 的整数（precision=0、step=1），宽度铺满整行。 -->
        <el-form-item label="销售量（辆）" prop="salesQuantity">
          <el-input-number v-model="form.salesQuantity" :min="1" :max="10000000" :step="1" :precision="0" controls-position="right" placeholder="请输入正整数" style="width: 100%" />
        </el-form-item>
        <!-- 金额试算条：把 previewPrice、销售量和 previewAmount 三个计算属性排成“单价 × 数量 = 预计销售额”，随输入实时变化。 -->
        <div class="amount-preview">
          <div><small>成交单价</small><strong>¥ {{ money(previewPrice) }}</strong></div>
          <span class="times">×</span>
          <div><small>销售量</small><strong>{{ Number(form.salesQuantity || 0).toLocaleString('zh-CN') }} 辆</strong></div>
          <span class="equals">=</span>
          <div class="total"><small>预计销售额</small><strong>¥ {{ money(previewAmount) }}</strong></div>
        </div>
      </el-form>
      <!-- 底部按钮：取消只关闭弹窗；确认按钮的 loading 跟随 saving，并按新增或编辑模式显示不同文字。 -->
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">{{ isEdit ? '保存修改' : '创建记录' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
/* 页面与页头：顶部留白 34px；页头左右两端分布、底边对齐，左侧为标题和说明，右侧为导出与新增按钮。 */
.page { padding-top: 34px; }
.page-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 24px; margin-bottom: 24px; }
/* 页头文字层级：金色英文眉题配渐隐短线，主标题使用展示字体与 clamp 自适应字号，说明文字为灰蓝色小字。 */
.eyebrow { display: flex; align-items: center; gap: 8px; color: #a4763d; font-family: var(--font-display); font-size: 10px; font-weight: 700; letter-spacing: .21em; }
.eyebrow span { width: 22px; height: 1px; background: linear-gradient(90deg, #b7874d, transparent); }
.page-head h1 { margin: 11px 0 8px; font-family: var(--font-display); font-size: clamp(30px, 3vw, 40px); font-weight: 700; color: #152238; letter-spacing: .02em; }
.page-head p { margin: 0; color: #7b8492; font-size: 13.5px; }
/* 页头操作区：导出与新增按钮横向排列，空间不足时换行，整体靠右对齐。 */
.head-actions { display: flex; gap: 10px; flex-wrap: wrap; justify-content: flex-end; }
.head-actions .el-icon { margin-right: 5px; }
/* 筛选区与表格区共用的卡片外观：纸白底、细边框、22px 大圆角与柔和投影。 */
.filter-card, .table-card {
  background: var(--paper); border: 1px solid rgba(24, 38, 60, 0.07); border-radius: 22px; box-shadow: 0 16px 42px rgba(21, 34, 54, 0.055);
}
.filter-card { padding: 22px 24px 24px; margin-bottom: 18px; }
/* 筛选区头部：左侧图标、标题与说明，右侧“筛选结果 N 条”胶囊；结果数来自后端返回的 total。 */
.filter-head { display: flex; align-items: center; justify-content: space-between; gap: 16px; margin-bottom: 19px; }
.filter-title { display: flex; align-items: center; gap: 11px; }
.filter-icon { width: 36px; height: 36px; display: grid; place-items: center; border-radius: 11px; color: #815c30; background: linear-gradient(145deg, #f8ecd5, #f0ddba); }
.filter-title div { display: flex; flex-direction: column; gap: 3px; }
.filter-title strong { font-size: 14.5px; color: #1e2a3d; }
.filter-title small { color: #8a93a1; font-size: 11px; }
.result-chip { padding: 6px 13px; border-radius: 999px; font-size: 11.5px; color: #7f6a4e; background: #f6efe3; white-space: nowrap; }
.result-chip b { color: #9d6526; font-family: var(--font-display); font-size: 13px; margin: 0 2px; }
/* 筛选表单布局：桌面端五列网格，依次为地区、品牌、季度、销售量范围、操作按钮；每列宽度按内容需要分配。 */
.filter-grid { display: grid; grid-template-columns: 1.05fr 1.05fr .75fr 1.4fr auto; gap: 16px; align-items: end; }
.filter-item-label, .filter-item > label { display: block; margin: 0 0 8px 2px; font-size: 11.5px; font-weight: 600; color: #667085; letter-spacing: .03em; }
.filter-item :deep(.el-select), .filter-item :deep(.el-input-number) { width: 100%; }
.filter-item :deep(.el-input-number .el-input__inner) { text-align: left; }
/* 销售量范围输入：最小与最大值两个输入框横向排列，中间用短横线分隔。 */
.range-inputs { display: flex; align-items: center; gap: 7px; }
.range-inputs > span { color: #a6acb6; }
.filter-actions { display: flex; gap: 8px; padding-bottom: 1px; }
.filter-actions .el-button + .el-button { margin-left: 0; }
.filter-actions .el-icon { margin-right: 4px; }
/* 品牌下拉选项：品牌色圆点在左、品牌名居中、类别名称以更小的暖灰字附在右侧。 */
.brand-option { display: inline-flex; align-items: center; gap: 7px; font-weight: 500; }
.brand-option i { width: 7px; height: 7px; border-radius: 50%; }
.brand-option small { color: #9a8a74; font-size: 10px; margin-left: 3px; }
/* 表格卡片：在共用卡片样式上增加内边距，并隐藏超出圆角的内容；头部是标题、排序提示与实时数据图例。 */
.table-card { padding: 20px 22px 18px; overflow: hidden; }
.table-card-head { display: flex; align-items: center; justify-content: space-between; gap: 14px; padding: 2px 4px 16px; }
.table-card-head > div:first-child { display: flex; align-items: baseline; gap: 10px; }
.table-card-head strong { color: #1c2a40; font-size: 15px; }
.table-card-head small { color: #9098a5; font-size: 11px; }
.legend-hint { display: flex; align-items: center; gap: 6px; color: #8b93a0; font-size: 11px; white-space: nowrap; }
.legend-hint .dot { width: 6px; height: 6px; border-radius: 50%; background: #37b994; box-shadow: 0 0 0 3px rgba(55,185,148,.12); }
/* 表格内的行样式：编号做成浅金底等宽字徽标，地区加粗，季度用灰蓝胶囊，品牌前带彩色竖条，销售量为深色半粗体，金额列加粗突出。 */
.record-no { font-family: Consolas, "Bahnschrift", monospace; font-weight: 700; color: #8e6738; background: #f8f1e5; padding: 4px 9px; border-radius: 7px; letter-spacing: .05em; }
.region-cell { font-weight: 600; color: #24334b; }
.quarter-pill { display: inline-block; padding: 4px 10px; border-radius: 999px; font-size: 11.5px; font-weight: 600; color: #405b7a; background: #edf2f8; }
.brand-cell { display: inline-flex; align-items: center; gap: 7px; }
.brand-cell i { width: 6px; height: 16px; border-radius: 99px; }
.brand-cell b { font-weight: 650; color: #202d41; }
.cat-tag { --el-tag-border-color: rgba(158, 119, 64, .24); --el-tag-text-color: #8c6a3c; --el-tag-bg-color: transparent; padding: 0 7px; height: 21px; font-size: 10px; font-weight: 500; }
.qty { color: #29384e; font-weight: 600; }
.muted-num { color: #5d6b7e; }
.amount { color: #14243b; font-weight: 700; }
/* 行内操作按钮：编辑为蓝灰文字按钮，悬停时浅蓝底；删除为红色图标按钮，悬停时浅红底。 */
.row-action { display: inline-flex; align-items: center; justify-content: center; gap: 4px; height: 30px; padding: 0 9px; border-radius: 9px; border: 1px solid transparent; background: transparent; cursor: pointer; transition: all .18s ease; vertical-align: middle; }
.row-action.edit { color: #476281; font-size: 11.5px; font-weight: 600; margin-right: 3px; }
.row-action.edit:hover { background: #edf3fa; border-color: #dbe7f3; color: #1b3e69; }
.row-action.delete { color: #b96161; width: 30px; padding: 0; }
.row-action.delete:hover { background: #fcecec; border-color: #f6dada; color: #b33c3c; }
/* 分页条：左侧是总条数与页码说明，右侧是 Element Plus 分页组件；两端分布，空间不足时自动换行。 */
.pager-row { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 18px 4px 2px; flex-wrap: wrap; }
.pager-row > span { color: #838d9c; font-size: 12px; }
.pager-row > span b { color: #8b6639; }
/* 空状态：居中纵向排列搜索图标、主提示与操作建议，用于筛选无结果或暂无记录时。 */
.empty-state { display: flex; flex-direction: column; align-items: center; gap: 6px; padding: 38px 0 42px; }
.empty-icon { width: 58px; height: 58px; display: grid; place-items: center; border-radius: 18px; color: #b29b7c; background: #f9f3e8; margin-bottom: 6px; }
.empty-state strong { color: #4c596b; font-size: 14px; }
.empty-state span { color: #9aa2ad; font-size: 12px; }
/* 弹窗提示条：浅暖色底配棕色小字，左侧信息图标，用来解释成交单价快照与编号生成规则。 */
.dialog-tip { display: flex; gap: 8px; margin-bottom: 17px; padding: 10px 12px; border-radius: 11px; color: #7b684f; background: #faf4e9; border: 1px solid #f1e4cb; font-size: 12px; line-height: 1.6; }
.dialog-tip .el-icon { margin-top: 2px; color: #b4884c; flex: none; }
/* 弹窗表单行：子项横向排列，.grow 让普通字段均分宽度，.quarter-field 固定 130px 给季度下拉；窄屏时改为纵向堆叠。 */
.form-row { display: flex; gap: 14px; }
.form-row .grow { flex: 1; min-width: 0; }
.form-row .quarter-field { width: 130px; flex: none; }
.form-row :deep(.el-select) { width: 100%; }
/* 金额试算条：深蓝渐变底、白字，横向展示“成交单价 × 销售量 = 预计销售额”，最后的合计金额用金色强调。 */
.amount-preview { display: flex; align-items: center; gap: 12px; padding: 15px 17px; margin-top: 2px; border-radius: 15px; background: linear-gradient(120deg, #10203a, #1b3354); color: #fff; box-shadow: 0 12px 26px rgba(19, 38, 67, .16); }
.amount-preview div { display: flex; flex-direction: column; gap: 4px; min-width: 0; }
.amount-preview small { font-size: 10px; color: rgba(213, 225, 243, .55); letter-spacing: .04em; }
.amount-preview strong { font-family: var(--font-display); font-size: 14px; font-weight: 600; white-space: nowrap; }
.amount-preview .times, .amount-preview .equals { color: rgba(232, 192, 120, .65); font-size: 15px; margin-top: 8px; }
.amount-preview .total { margin-left: auto; text-align: right; }
.amount-preview .total strong { color: #f5d794; font-size: 17px; }
/* 响应式断点：≤1180px 筛选网格改三列、操作按钮独占一行；≤820px 两列并收紧表格内边距；≤560px 全部单列，表单与金额试算条改为纵向或换行排列。 */
@media (max-width: 1180px) { .filter-grid { grid-template-columns: repeat(3, 1fr); } .filter-actions { grid-column: span 3; } }
@media (max-width: 820px) { .page-head { flex-direction: column; align-items: flex-start; } .head-actions { justify-content: flex-start; } .filter-grid { grid-template-columns: 1fr 1fr; } .filter-actions { grid-column: span 2; } .range-item { grid-column: span 2; } .table-card { padding: 16px 12px 14px; } }
@media (max-width: 560px) { .filter-grid { grid-template-columns: 1fr; } .filter-actions, .range-item { grid-column: span 1; } .filter-head { align-items: flex-start; flex-direction: column; } .form-row { flex-direction: column; gap: 0; } .form-row .quarter-field { width: 100%; } .amount-preview { flex-wrap: wrap; } .amount-preview .total { margin-left: 0; text-align: left; } }
</style>
