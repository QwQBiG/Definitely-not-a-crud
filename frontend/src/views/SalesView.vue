<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { brandApi, exportSales, salesApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const loading = ref(false)
const exporting = ref(false)
const rows = ref([])
const total = ref(0)
const brands = ref([])
const tableRef = ref(null)

const filters = reactive({
  region: '',
  brandId: null,
  quarter: null,
  minQuantity: null,
  maxQuantity: null
})
const pager = reactive({ page: 1, pageSize: 10 })
const sorter = reactive({ sortBy: 'recordNo', sortOrder: 'asc' })

const regionOptions = ['北京', '上海', '南昌', '深圳']
const quarterOptions = [1, 2, 3, 4]

const brandColors = {
  红旗: '#c9954d',
  中华: '#d77f54',
  昌河: '#5a93cb',
  东风: '#249f8d',
  吉利: '#8871d8'
}

function brandColor(name) {
  return brandColors[name] || '#9a7d54'
}

function money(value) {
  return Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

function buildParams() {
  const params = {
    page: pager.page,
    pageSize: pager.pageSize,
    sortBy: sorter.sortBy,
    sortOrder: sorter.sortOrder
  }
  if (filters.region && filters.region.trim()) params.region = filters.region.trim()
  if (filters.brandId) params.brandId = filters.brandId
  if (filters.quarter) params.quarter = filters.quarter
  if (filters.minQuantity !== null && filters.minQuantity !== undefined && filters.minQuantity !== '') params.minQuantity = filters.minQuantity
  if (filters.maxQuantity !== null && filters.maxQuantity !== undefined && filters.maxQuantity !== '') params.maxQuantity = filters.maxQuantity
  return params
}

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
    loading.value = false
  }
}

async function loadBrands() {
  try {
    brands.value = await brandApi.list()
  } catch (error) {
    ElMessage.error(error.message || '品牌列表加载失败')
  }
}

function search() {
  if (filters.minQuantity != null && filters.maxQuantity != null && filters.minQuantity > filters.maxQuantity) {
    ElMessage.warning('最小销售量不能大于最大销售量')
    return
  }
  pager.page = 1
  load()
}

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

function onSortChange({ prop, order }) {
  if (!order) {
    sorter.sortBy = 'recordNo'
    sorter.sortOrder = 'asc'
  } else {
    sorter.sortBy = prop
    sorter.sortOrder = order === 'descending' ? 'desc' : 'asc'
  }
  pager.page = 1
  load()
}

function onPageChange(page) {
  pager.page = page
  load()
}

function onSizeChange(size) {
  pager.pageSize = size
  pager.page = 1
  load()
}

/* ------------------------------ 新增 / 编辑 ------------------------------ */
const dialogVisible = ref(false)
const saving = ref(false)
const formRef = ref(null)
const editingRow = ref(null)
const form = reactive({
  recordNo: '',
  region: '',
  quarter: null,
  brandId: null,
  salesQuantity: null
})

const isEdit = computed(() => Boolean(editingRow.value))
const rules = {
  region: [{ required: true, message: '请选择或输入销售地区', trigger: 'change' }],
  quarter: [{ required: true, message: '请选择季度', trigger: 'change' }],
  brandId: [{ required: true, message: '请选择品牌', trigger: 'change' }],
  salesQuantity: [{ required: true, message: '请输入销售量', trigger: 'blur' }]
}

const selectedBrand = computed(() => brands.value.find((item) => item.id === form.brandId) || null)
const previewPrice = computed(() => {
  if (!selectedBrand.value) return 0
  if (editingRow.value && editingRow.value.brandId === form.brandId) {
    return Number(editingRow.value.unitPrice)
  }
  return Number(selectedBrand.value.unitPrice)
})
const previewAmount = computed(() => previewPrice.value * Number(form.salesQuantity || 0))

function resetForm() {
  form.recordNo = ''
  form.region = ''
  form.quarter = null
  form.brandId = null
  form.salesQuantity = null
  formRef.value?.clearValidate()
}

function openCreate() {
  editingRow.value = null
  resetForm()
  dialogVisible.value = true
}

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
  const payload = {
    recordNo: form.recordNo ? form.recordNo.trim() : '',
    region: form.region.trim(),
    quarter: form.quarter,
    brandId: form.brandId,
    salesQuantity: form.salesQuantity
  }
  try {
    if (isEdit.value) {
      await salesApi.update(editingRow.value.id, payload)
      ElMessage.success('销售记录已更新')
    } else {
      const created = await salesApi.create(payload)
      ElMessage.success(`销售记录 ${created.recordNo} 已创建`)
    }
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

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

onMounted(async () => {
  await Promise.all([loadBrands(), load()])
})
</script>

<template>
  <div class="page sales-page">
    <header class="page-head">
      <div>
        <div class="eyebrow"><span></span>SALES RECORDS</div>
        <h1>销售记录</h1>
        <p>维护每一个地区、季度与品牌的销量汇总，成交单价由系统按规则生成快照。</p>
      </div>
      <div class="head-actions">
        <el-button :loading="exporting" @click="doExport"><el-icon><Download /></el-icon><span>导出 Excel</span></el-button>
        <el-button type="primary" @click="openCreate"><el-icon><Plus /></el-icon><span>新增销售记录</span></el-button>
      </div>
    </header>

    <section class="filter-card">
      <div class="filter-head">
        <div class="filter-title"><span class="filter-icon"><el-icon><Filter /></el-icon></span><div><strong>多关键字筛选</strong><small>所有条件可自由组合，多个条件之间为“同时满足”</small></div></div>
        <div class="result-chip">筛选结果 <b>{{ total }}</b> 条</div>
      </div>
      <div class="filter-grid">
        <div class="filter-item">
          <label>销售地区</label>
          <el-select v-model="filters.region" placeholder="全部地区" clearable filterable allow-create default-first-option @keyup.enter="search">
            <el-option v-for="item in regionOptions" :key="item" :label="item" :value="item" />
          </el-select>
        </div>
        <div class="filter-item">
          <label>汽车品牌</label>
          <el-select v-model="filters.brandId" placeholder="全部品牌" clearable @change="search">
            <el-option v-for="item in brands" :key="item.id" :label="item.brandName" :value="item.id">
              <span class="brand-option"><i :style="{ background: brandColor(item.brandName) }"></i>{{ item.brandName }}<small>{{ item.categoryName }}</small></span>
            </el-option>
          </el-select>
        </div>
        <div class="filter-item">
          <label>季度</label>
          <el-select v-model="filters.quarter" placeholder="全部季度" clearable @change="search">
            <el-option v-for="q in quarterOptions" :key="q" :label="`${q}季度`" :value="q" />
          </el-select>
        </div>
        <div class="filter-item range-item">
          <label>销售量范围（辆）</label>
          <div class="range-inputs">
            <el-input-number v-model="filters.minQuantity" :min="0" :max="10000000" :controls="false" placeholder="最小" @keyup.enter="search" />
            <span>—</span>
            <el-input-number v-model="filters.maxQuantity" :min="0" :max="10000000" :controls="false" placeholder="最大" @keyup.enter="search" />
          </div>
        </div>
        <div class="filter-actions">
          <el-button type="primary" @click="search"><el-icon><Search /></el-icon><span>查询</span></el-button>
          <el-button @click="resetFilters"><el-icon><RefreshLeft /></el-icon><span>重置</span></el-button>
        </div>
      </div>
    </section>

    <section class="table-card">
      <div class="table-card-head">
        <div><strong>销量明细</strong><small>点击列标题可按该字段排序</small></div>
        <div class="legend-hint"><span class="dot"></span> 当前为数据库实时数据</div>
      </div>
      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="rows"
        style="width: 100%"
        @sort-change="onSortChange"
        :default-sort="{ prop: 'recordNo', order: 'ascending' }"
        element-loading-text="正在读取销售记录…"
      >
        <el-table-column prop="recordNo" label="编号" width="96" sortable="custom">
          <template #default="{ row }"><span class="record-no">{{ row.recordNo }}</span></template>
        </el-table-column>
        <el-table-column prop="region" label="地区" min-width="92" sortable="custom">
          <template #default="{ row }"><span class="region-cell">{{ row.region }}</span></template>
        </el-table-column>
        <el-table-column prop="quarter" label="季度" width="96" sortable="custom">
          <template #default="{ row }"><span class="quarter-pill">{{ row.quarterLabel }}</span></template>
        </el-table-column>
        <el-table-column prop="brandName" label="品牌" min-width="132" sortable="custom">
          <template #default="{ row }">
            <span class="brand-cell"><i :style="{ background: brandColor(row.brandName) }"></i><b>{{ row.brandName }}</b><el-tag size="small" effect="plain" class="cat-tag">{{ row.categoryCode === 'LUXURY' ? '豪华型' : row.categoryCode === 'FAMILY' ? '家用型' : '经济型' }}</el-tag></span>
          </template>
        </el-table-column>
        <el-table-column prop="salesQuantity" label="销售量（辆）" width="142" align="right" sortable="custom">
          <template #default="{ row }"><span class="tabular-nums qty">{{ Number(row.salesQuantity).toLocaleString('zh-CN') }}</span></template>
        </el-table-column>
        <el-table-column prop="unitPrice" label="成交单价（元）" width="154" align="right" sortable="custom">
          <template #default="{ row }"><span class="tabular-nums muted-num">{{ money(row.unitPrice) }}</span></template>
        </el-table-column>
        <el-table-column prop="salesAmount" label="销售额（元）" width="172" align="right" sortable="custom">
          <template #default="{ row }"><span class="tabular-nums amount">{{ money(row.salesAmount) }}</span></template>
        </el-table-column>
        <el-table-column label="操作" width="132" fixed="right" align="right">
          <template #default="{ row }">
            <button class="row-action edit" title="编辑记录" @click="openEdit(row)"><el-icon><EditPen /></el-icon><span>编辑</span></button>
            <button v-if="auth.isAdmin" class="row-action delete" title="删除记录" @click="remove(row)"><el-icon><Delete /></el-icon></button>
          </template>
        </el-table-column>
        <template #empty>
          <div class="empty-state">
            <div class="empty-icon"><el-icon :size="28"><Search /></el-icon></div>
            <strong>没有找到匹配的销售记录</strong>
            <span>试试减少筛选条件，或者新增一条销售记录。</span>
          </div>
        </template>
      </el-table>
      <div class="pager-row">
        <span>共 <b>{{ total }}</b> 条记录 · 第 {{ pager.page }} / {{ Math.max(1, Math.ceil(total / pager.pageSize)) }} 页</span>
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

    <el-dialog v-model="dialogVisible" :title="isEdit ? '编辑销售记录' : '新增销售记录'" width="560px" :close-on-click-modal="false" destroy-on-close>
      <div class="dialog-tip">
        <el-icon><InfoFilled /></el-icon>
        <span>{{ isEdit ? '同一品牌继续沿用原成交单价快照；更换品牌或新增时采用该品牌当前指导价。' : '成交单价自动取所选品牌的当前指导价，编号留空时系统生成下一个三位编号。' }}</span>
      </div>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="save">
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
        <el-form-item label="销售量（辆）" prop="salesQuantity">
          <el-input-number v-model="form.salesQuantity" :min="1" :max="10000000" :step="1" :precision="0" controls-position="right" placeholder="请输入正整数" style="width: 100%" />
        </el-form-item>
        <div class="amount-preview">
          <div><small>成交单价</small><strong>¥ {{ money(previewPrice) }}</strong></div>
          <span class="times">×</span>
          <div><small>销售量</small><strong>{{ Number(form.salesQuantity || 0).toLocaleString('zh-CN') }} 辆</strong></div>
          <span class="equals">=</span>
          <div class="total"><small>预计销售额</small><strong>¥ {{ money(previewAmount) }}</strong></div>
        </div>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">{{ isEdit ? '保存修改' : '创建记录' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.page { padding-top: 34px; }
.page-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 24px; margin-bottom: 24px; }
.eyebrow { display: flex; align-items: center; gap: 8px; color: #a4763d; font-family: var(--font-display); font-size: 10px; font-weight: 700; letter-spacing: .21em; }
.eyebrow span { width: 22px; height: 1px; background: linear-gradient(90deg, #b7874d, transparent); }
.page-head h1 { margin: 11px 0 8px; font-family: var(--font-display); font-size: clamp(30px, 3vw, 40px); font-weight: 700; color: #152238; letter-spacing: .02em; }
.page-head p { margin: 0; color: #7b8492; font-size: 13.5px; }
.head-actions { display: flex; gap: 10px; flex-wrap: wrap; justify-content: flex-end; }
.head-actions .el-icon { margin-right: 5px; }
.filter-card, .table-card {
  background: var(--paper); border: 1px solid rgba(24, 38, 60, 0.07); border-radius: 22px; box-shadow: 0 16px 42px rgba(21, 34, 54, 0.055);
}
.filter-card { padding: 22px 24px 24px; margin-bottom: 18px; }
.filter-head { display: flex; align-items: center; justify-content: space-between; gap: 16px; margin-bottom: 19px; }
.filter-title { display: flex; align-items: center; gap: 11px; }
.filter-icon { width: 36px; height: 36px; display: grid; place-items: center; border-radius: 11px; color: #815c30; background: linear-gradient(145deg, #f8ecd5, #f0ddba); }
.filter-title div { display: flex; flex-direction: column; gap: 3px; }
.filter-title strong { font-size: 14.5px; color: #1e2a3d; }
.filter-title small { color: #8a93a1; font-size: 11px; }
.result-chip { padding: 6px 13px; border-radius: 999px; font-size: 11.5px; color: #7f6a4e; background: #f6efe3; white-space: nowrap; }
.result-chip b { color: #9d6526; font-family: var(--font-display); font-size: 13px; margin: 0 2px; }
.filter-grid { display: grid; grid-template-columns: 1.05fr 1.05fr .75fr 1.4fr auto; gap: 16px; align-items: end; }
.filter-item-label, .filter-item > label { display: block; margin: 0 0 8px 2px; font-size: 11.5px; font-weight: 600; color: #667085; letter-spacing: .03em; }
.filter-item :deep(.el-select), .filter-item :deep(.el-input-number) { width: 100%; }
.filter-item :deep(.el-input-number .el-input__inner) { text-align: left; }
.range-inputs { display: flex; align-items: center; gap: 7px; }
.range-inputs > span { color: #a6acb6; }
.filter-actions { display: flex; gap: 8px; padding-bottom: 1px; }
.filter-actions .el-button + .el-button { margin-left: 0; }
.filter-actions .el-icon { margin-right: 4px; }
.brand-option { display: inline-flex; align-items: center; gap: 7px; font-weight: 500; }
.brand-option i { width: 7px; height: 7px; border-radius: 50%; }
.brand-option small { color: #9a8a74; font-size: 10px; margin-left: 3px; }
.table-card { padding: 20px 22px 18px; overflow: hidden; }
.table-card-head { display: flex; align-items: center; justify-content: space-between; gap: 14px; padding: 2px 4px 16px; }
.table-card-head > div:first-child { display: flex; align-items: baseline; gap: 10px; }
.table-card-head strong { color: #1c2a40; font-size: 15px; }
.table-card-head small { color: #9098a5; font-size: 11px; }
.legend-hint { display: flex; align-items: center; gap: 6px; color: #8b93a0; font-size: 11px; white-space: nowrap; }
.legend-hint .dot { width: 6px; height: 6px; border-radius: 50%; background: #37b994; box-shadow: 0 0 0 3px rgba(55,185,148,.12); }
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
.row-action { display: inline-flex; align-items: center; justify-content: center; gap: 4px; height: 30px; padding: 0 9px; border-radius: 9px; border: 1px solid transparent; background: transparent; cursor: pointer; transition: all .18s ease; vertical-align: middle; }
.row-action.edit { color: #476281; font-size: 11.5px; font-weight: 600; margin-right: 3px; }
.row-action.edit:hover { background: #edf3fa; border-color: #dbe7f3; color: #1b3e69; }
.row-action.delete { color: #b96161; width: 30px; padding: 0; }
.row-action.delete:hover { background: #fcecec; border-color: #f6dada; color: #b33c3c; }
.pager-row { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 18px 4px 2px; flex-wrap: wrap; }
.pager-row > span { color: #838d9c; font-size: 12px; }
.pager-row > span b { color: #8b6639; }
.empty-state { display: flex; flex-direction: column; align-items: center; gap: 6px; padding: 38px 0 42px; }
.empty-icon { width: 58px; height: 58px; display: grid; place-items: center; border-radius: 18px; color: #b29b7c; background: #f9f3e8; margin-bottom: 6px; }
.empty-state strong { color: #4c596b; font-size: 14px; }
.empty-state span { color: #9aa2ad; font-size: 12px; }
.dialog-tip { display: flex; gap: 8px; margin-bottom: 17px; padding: 10px 12px; border-radius: 11px; color: #7b684f; background: #faf4e9; border: 1px solid #f1e4cb; font-size: 12px; line-height: 1.6; }
.dialog-tip .el-icon { margin-top: 2px; color: #b4884c; flex: none; }
.form-row { display: flex; gap: 14px; }
.form-row .grow { flex: 1; min-width: 0; }
.form-row .quarter-field { width: 130px; flex: none; }
.form-row :deep(.el-select) { width: 100%; }
.amount-preview { display: flex; align-items: center; gap: 12px; padding: 15px 17px; margin-top: 2px; border-radius: 15px; background: linear-gradient(120deg, #10203a, #1b3354); color: #fff; box-shadow: 0 12px 26px rgba(19, 38, 67, .16); }
.amount-preview div { display: flex; flex-direction: column; gap: 4px; min-width: 0; }
.amount-preview small { font-size: 10px; color: rgba(213, 225, 243, .55); letter-spacing: .04em; }
.amount-preview strong { font-family: var(--font-display); font-size: 14px; font-weight: 600; white-space: nowrap; }
.amount-preview .times, .amount-preview .equals { color: rgba(232, 192, 120, .65); font-size: 15px; margin-top: 8px; }
.amount-preview .total { margin-left: auto; text-align: right; }
.amount-preview .total strong { color: #f5d794; font-size: 17px; }
@media (max-width: 1180px) { .filter-grid { grid-template-columns: repeat(3, 1fr); } .filter-actions { grid-column: span 3; } }
@media (max-width: 820px) { .page-head { flex-direction: column; align-items: flex-start; } .head-actions { justify-content: flex-start; } .filter-grid { grid-template-columns: 1fr 1fr; } .filter-actions { grid-column: span 2; } .range-item { grid-column: span 2; } .table-card { padding: 16px 12px 14px; } }
@media (max-width: 560px) { .filter-grid { grid-template-columns: 1fr; } .filter-actions, .range-item { grid-column: span 1; } .filter-head { align-items: flex-start; flex-direction: column; } .form-row { flex-direction: column; gap: 0; } .form-row .quarter-field { width: 100%; } .amount-preview { flex-wrap: wrap; } .amount-preview .total { margin-left: 0; text-align: left; } }
</style>
