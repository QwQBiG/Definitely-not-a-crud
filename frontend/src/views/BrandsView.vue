<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { brandApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const brands = ref([])
const loading = ref(true)
const dialogVisible = ref(false)
const saving = ref(false)
const editing = ref(null)
const formRef = ref(null)

const categories = [
  { code: 'LUXURY', name: '豪华型', warranty: 5, rate: '2.00', desc: '旗舰车型，尊享更长质保与更高提成', color: '#c9954d', soft: '#f8eedb', icon: 'Trophy' },
  { code: 'FAMILY', name: '家用型', warranty: 4, rate: '1.50', desc: '主流家庭座驾，均衡质保与激励', color: '#3b8fa3', soft: '#e7f3f5', icon: 'House' },
  { code: 'ECONOMY', name: '经济型', warranty: 3, rate: '1.00', desc: '高性价比之选，轻享基础保障', color: '#7a74c9', soft: '#efedfb', icon: 'Sunny' }
]

const form = reactive({ brandName: '', unitPrice: null, categoryCode: 'FAMILY' })
const rules = {
  brandName: [{ required: true, message: '请输入品牌名称', trigger: 'blur' }],
  unitPrice: [{ required: true, message: '请输入品牌单价', trigger: 'blur' }],
  categoryCode: [{ required: true, message: '请选择车型类别', trigger: 'change' }]
}

const categoryMap = computed(() => Object.fromEntries(categories.map((c) => [c.code, c])))
const selectedCategory = computed(() => categoryMap.value[form.categoryCode] || categories[1])
const brandCountByCategory = computed(() => {
  const counts = { LUXURY: 0, FAMILY: 0, ECONOMY: 0 }
  brands.value.forEach((b) => { counts[b.categoryCode] = (counts[b.categoryCode] || 0) + 1 })
  return counts
})

function money(value) {
  return Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

function decoration(code) {
  return categoryMap.value[code] || categories[1]
}

async function load() {
  loading.value = true
  try {
    brands.value = await brandApi.list()
  } catch (error) {
    ElMessage.error(error.message || '品牌列表加载失败')
  } finally {
    loading.value = false
  }
}

function resetForm() {
  form.brandName = ''
  form.unitPrice = null
  form.categoryCode = 'FAMILY'
  formRef.value?.clearValidate()
}

function openCreate() {
  editing.value = null
  resetForm()
  dialogVisible.value = true
}

function openEdit(brand) {
  editing.value = brand
  form.brandName = brand.brandName
  form.unitPrice = Number(brand.unitPrice)
  form.categoryCode = brand.categoryCode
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
  if (!form.unitPrice || form.unitPrice <= 0) {
    ElMessage.warning('品牌单价必须大于 0')
    return
  }
  saving.value = true
  const payload = { brandName: form.brandName.trim(), unitPrice: form.unitPrice, categoryCode: form.categoryCode }
  try {
    if (editing.value) {
      await brandApi.update(editing.value.id, payload)
      ElMessage.success('品牌信息已更新')
    } else {
      await brandApi.create(payload)
      ElMessage.success('新品牌已创建')
    }
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

async function remove(brand) {
  try {
    await ElMessageBox.confirm(
      `确定删除品牌“${brand.brandName}”吗？已经产生销售记录的品牌会被系统保护、无法删除。`,
      '删除确认',
      { confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  try {
    await brandApi.remove(brand.id)
    ElMessage.success('品牌已删除')
    await load()
  } catch (error) {
    ElMessage.error(error.message || '删除失败')
  }
}

onMounted(load)
</script>

<template>
  <div class="page brands-page">
    <header class="page-head">
      <div>
        <div class="eyebrow"><span></span>BRAND PORTFOLIO</div>
        <h1>品牌与价格</h1>
        <p>统一维护品牌指导价与车型定位，质保年限、提成比例由车型类别自动决定。</p>
      </div>
      <div class="head-actions">
        <span v-if="!auth.isAdmin" class="readonly-chip"><el-icon><View /></el-icon> 销售员仅可查看，管理员负责维护</span>
        <el-button v-if="auth.isAdmin" type="primary" @click="openCreate"><el-icon><Plus /></el-icon><span>新增品牌</span></el-button>
      </div>
    </header>

    <section class="category-strip">
      <div v-for="cat in categories" :key="cat.code" class="category-tile">
        <div class="category-icon" :style="{ color: cat.color, background: cat.soft }"><el-icon :size="22"><component :is="cat.icon" /></el-icon></div>
        <div class="category-copy">
          <div><strong>{{ cat.name }}</strong><em>{{ brandCountByCategory[cat.code] || 0 }} 个品牌</em></div>
          <p>{{ cat.desc }}</p>
        </div>
        <div class="category-facts">
          <span><b>{{ cat.warranty }}</b> 年质保</span>
          <i></i>
          <span>提成 <b>{{ cat.rate }}%</b></span>
        </div>
      </div>
    </section>

    <div v-if="loading" class="brand-grid">
      <div v-for="i in 5" :key="i" class="brand-skeleton"></div>
    </div>
    <div v-else-if="brands.length === 0" class="empty-box">
      <el-icon :size="34"><PriceTag /></el-icon>
      <h3>还没有维护任何品牌</h3>
      <p>新增品牌后就可以创建销售记录。</p>
    </div>
    <section v-else class="brand-grid">
      <article v-for="(brand, index) in brands" :key="brand.id" class="brand-card" :style="{ '--accent': decoration(brand.categoryCode).color, '--soft': decoration(brand.categoryCode).soft, animationDelay: `${index * 0.055}s` }">
        <div class="card-watermark font-display">{{ String(index + 1).padStart(2, '0') }}</div>
        <div class="brand-top">
          <div class="brand-avatar">{{ brand.brandName.slice(0, 1) }}</div>
          <div class="brand-title">
            <h3>{{ brand.brandName }}</h3>
            <span class="category-pill"><i></i>{{ brand.categoryName }}</span>
          </div>
          <div v-if="auth.isAdmin" class="card-actions">
            <button title="编辑品牌" @click="openEdit(brand)"><el-icon><EditPen /></el-icon></button>
            <button class="danger" title="删除品牌" @click="remove(brand)"><el-icon><Delete /></el-icon></button>
          </div>
        </div>
        <div class="price-block">
          <small>当前指导价</small>
          <div><span>¥</span><strong class="font-display">{{ money(brand.unitPrice) }}</strong><em>/ 辆</em></div>
        </div>
        <div class="brand-line"></div>
        <div class="brand-specs">
          <div>
            <el-icon :size="18"><CircleCheck /></el-icon>
            <div><small>整车质保</small><strong>{{ brand.warrantyYears }} <i>年</i></strong></div>
          </div>
          <div>
            <el-icon :size="18"><TrendCharts /></el-icon>
            <div><small>销售提成比例</small><strong>{{ brand.commissionRatePercent }} <i>%</i></strong></div>
          </div>
        </div>
        <div class="brand-foot">
          <span><el-icon><Lock /></el-icon> 改价仅影响之后新增或更换品牌时的成交价快照</span>
        </div>
      </article>
    </section>

    <p v-if="brands.length" class="page-note"><el-icon><InfoFilled /></el-icon>预计提成 = 该品牌销售额 × 对应车型提成比例，由 Vehicle 抽象父类与不同子类多态计算。</p>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑品牌信息' : '新增品牌'" width="540px" :close-on-click-modal="false" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="save">
        <el-form-item label="品牌名称" prop="brandName">
          <el-input v-model="form.brandName" placeholder="例如：红旗" maxlength="50" size="large" />
        </el-form-item>
        <el-form-item label="当前销售指导价（元）" prop="unitPrice">
          <el-input-number v-model="form.unitPrice" :min="0.01" :max="9999999999.99" :precision="2" :step="1000" controls-position="right" placeholder="请输入单价" style="width: 100%" size="large" />
        </el-form-item>
        <el-form-item label="车型类别" prop="categoryCode">
          <div class="category-picker">
            <button v-for="cat in categories" :key="cat.code" type="button" :class="{ active: form.categoryCode === cat.code }" :style="{ '--accent': cat.color, '--soft': cat.soft }" @click="form.categoryCode = cat.code">
              <span class="picker-icon"><el-icon :size="19"><component :is="cat.icon" /></el-icon></span>
              <strong>{{ cat.name }}</strong>
              <small>{{ cat.warranty }} 年质保 · {{ cat.rate }}% 提成</small>
            </button>
          </div>
        </el-form-item>
      </el-form>
      <div class="policy-preview">
        <div class="policy-icon" :style="{ color: selectedCategory.color, background: selectedCategory.soft }"><el-icon :size="22"><component :is="selectedCategory.icon" /></el-icon></div>
        <div><strong>{{ form.brandName || '新品牌' }} · {{ selectedCategory.name }}</strong><p>{{ selectedCategory.desc }}；整车质保 {{ selectedCategory.warranty }} 年，销售提成 {{ selectedCategory.rate }}%。</p></div>
      </div>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">{{ editing ? '保存修改' : '创建品牌' }}</el-button>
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
.head-actions { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; justify-content: flex-end; }
.head-actions .el-icon { margin-right: 5px; }
.readonly-chip { display: inline-flex; align-items: center; gap: 6px; padding: 8px 13px; border-radius: 999px; font-size: 11.5px; color: #786a55; background: #f5efe4; }
.category-strip { display: grid; grid-template-columns: repeat(3, 1fr); gap: 15px; margin-bottom: 20px; }
.category-tile { position: relative; display: flex; align-items: center; gap: 13px; padding: 18px 17px; border-radius: 19px; background: var(--paper); border: 1px solid rgba(24,38,60,.07); box-shadow: 0 12px 32px rgba(21,34,54,.045); overflow: hidden; }
.category-icon { width: 44px; height: 44px; flex: none; display: grid; place-items: center; border-radius: 13px; }
.category-copy { flex: 1; min-width: 0; }
.category-copy > div { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.category-copy strong { font-size: 14px; color: #1d2b40; }
.category-copy em { font-style: normal; font-size: 10px; padding: 2px 7px; border-radius: 999px; color: #8a6b42; background: #f7f0e4; }
.category-copy p { margin: 5px 0 0; font-size: 10.5px; color: #929aa7; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.category-facts { display: flex; align-items: center; gap: 8px; font-size: 10px; color: #8893a2; white-space: nowrap; }
.category-facts b { color: #34465e; font-family: var(--font-display); font-size: 12px; }
.category-facts i { width: 1px; height: 20px; background: #e8e2d8; }
.brand-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 18px; }
.brand-card { position: relative; padding: 23px 23px 0; border-radius: 24px; overflow: hidden; background: linear-gradient(155deg, #fffefb 0%, var(--paper) 60%, #f8f4ec 100%); border: 1px solid rgba(24,38,60,.075); box-shadow: 0 18px 42px rgba(21,34,54,.06); transition: transform .25s ease, box-shadow .25s ease; animation: fadeUp .5s both; }
.brand-card:hover { transform: translateY(-5px); box-shadow: 0 24px 50px rgba(21,34,54,.1); }
.brand-card::before { content: ""; position: absolute; left: 0; right: 0; top: 0; height: 4px; background: linear-gradient(90deg, var(--accent), transparent 85%); opacity: .9; }
.brand-card::after { content: ""; position: absolute; width: 170px; height: 170px; right: -65px; top: -70px; border-radius: 50%; background: radial-gradient(circle, var(--soft), transparent 68%); pointer-events: none; }
.card-watermark { position: absolute; right: 19px; top: 47px; font-size: 68px; line-height: 1; font-weight: 700; color: rgba(25, 38, 58, .035); letter-spacing: -.04em; pointer-events: none; }
.brand-top { position: relative; z-index: 1; display: flex; align-items: center; gap: 12px; }
.brand-avatar { width: 46px; height: 46px; flex: none; display: grid; place-items: center; border-radius: 14px; color: #fff; font-family: var(--font-display); font-size: 21px; font-weight: 700; background: linear-gradient(145deg, var(--accent), color-mix(in srgb, var(--accent) 68%, #1c2233)); box-shadow: 0 9px 18px color-mix(in srgb, var(--accent) 28%, transparent); }
.brand-title { flex: 1; min-width: 0; }
.brand-title h3 { margin: 0 0 5px; font-family: var(--font-display); font-size: 21px; font-weight: 700; color: #18263a; letter-spacing: .03em; }
.category-pill { display: inline-flex; align-items: center; gap: 5px; padding: 3px 9px; border-radius: 999px; color: var(--accent); background: var(--soft); font-size: 10.5px; font-weight: 600; }
.category-pill i { width: 5px; height: 5px; border-radius: 50%; background: var(--accent); }
.card-actions { display: flex; gap: 5px; align-self: flex-start; }
.card-actions button { width: 31px; height: 31px; display: grid; place-items: center; border: 1px solid #e8e3da; border-radius: 10px; color: #657488; background: rgba(255,255,255,.55); cursor: pointer; transition: all .18s ease; }
.card-actions button:hover { color: #1d3453; border-color: #b8c7d9; background: #fff; }
.card-actions button.danger:hover { color: #c04747; border-color: #f1cccc; background: #fff5f5; }
.price-block { position: relative; z-index: 1; margin-top: 25px; }
.price-block small { color: #8e98a7; font-size: 11px; letter-spacing: .04em; }
.price-block > div { display: flex; align-items: baseline; gap: 5px; margin-top: 4px; }
.price-block span { color: var(--accent); font-family: var(--font-display); font-size: 19px; font-weight: 600; }
.price-block strong { color: #16253b; font-size: clamp(28px, 2.35vw, 34px); font-weight: 700; letter-spacing: .005em; }
.price-block em { font-style: normal; font-size: 11px; color: #9aa2ad; margin-left: 3px; }
.brand-line { height: 1px; margin: 21px 0 16px; background: linear-gradient(90deg, #e7e1d7, transparent); }
.brand-specs { position: relative; z-index: 1; display: grid; grid-template-columns: 1fr 1fr; gap: 10px; padding-bottom: 20px; }
.brand-specs > div { display: flex; align-items: center; gap: 9px; color: var(--accent); }
.brand-specs > div > div { display: flex; flex-direction: column; gap: 3px; }
.brand-specs small { color: #8b96a4; font-size: 10px; }
.brand-specs strong { color: #23344c; font-family: var(--font-display); font-size: 19px; line-height: 1; }
.brand-specs strong i { font-style: normal; font-size: 10.5px; font-weight: 500; color: #7e8a9a; }
.brand-foot { position: relative; z-index: 1; margin: 0 -23px; padding: 11px 23px; background: rgba(238, 232, 220, .5); border-top: 1px solid rgba(24,38,60,.055); color: #8892a0; font-size: 10px; display: flex; align-items: center; gap: 5px; }
.page-note { display: flex; align-items: center; gap: 6px; margin: 18px 3px 0; color: #8d95a0; font-size: 11.5px; }
.brand-skeleton { height: 280px; border-radius: 24px; background: linear-gradient(110deg, #edeae4 30%, #f8f6f1 50%, #edeae4 70%); background-size: 220% 100%; animation: sk 1.5s infinite; }
@keyframes sk { to { background-position: -220% 0; } }
.empty-box { display: flex; flex-direction: column; align-items: center; padding: 60px; border-radius: 24px; background: var(--paper); color: #a58b67; }
.empty-box h3 { margin: 13px 0 5px; color: #455368; font-family: var(--font-display); }
.empty-box p { margin: 0; color: #8e98a5; font-size: 12px; }
.category-picker { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; width: 100%; }
.category-picker button { display: flex; flex-direction: column; align-items: center; gap: 5px; padding: 14px 8px 12px; border-radius: 15px; background: #faf9f6; border: 1.5px solid #ebe7df; cursor: pointer; transition: all .2s ease; }
.category-picker button:hover { border-color: var(--accent); }
.category-picker button.active { border-color: var(--accent); background: var(--soft); box-shadow: 0 7px 16px color-mix(in srgb, var(--accent) 13%, transparent); }
.picker-icon { width: 34px; height: 34px; display: grid; place-items: center; border-radius: 10px; color: var(--accent); background: var(--soft); }
.category-picker button.active .picker-icon { background: rgba(255,255,255,.65); }
.category-picker strong { color: #26364c; font-size: 13px; }
.category-picker small { color: #8d97a5; font-size: 9.5px; }
.policy-preview { display: flex; gap: 11px; margin-top: 5px; padding: 14px 15px; border-radius: 15px; background: #fbf8f2; border: 1px solid #f0e9db; }
.policy-icon { width: 40px; height: 40px; flex: none; display: grid; place-items: center; border-radius: 12px; }
.policy-preview strong { color: #293a50; font-size: 13px; }
.policy-preview p { margin: 4px 0 0; color: #7e8998; font-size: 11.5px; line-height: 1.65; }
@media (max-width: 1180px) { .brand-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } .category-strip { grid-template-columns: 1fr; } .category-copy p { white-space: normal; } }
@media (max-width: 760px) { .page-head { flex-direction: column; align-items: flex-start; } .head-actions { justify-content: flex-start; } .brand-grid { grid-template-columns: 1fr; } .category-picker { grid-template-columns: 1fr; } }
</style>
