<script setup>
// 品牌与价格页面：展示各车型类别的质保、提成规则和品牌卡片。
// 管理员可以新增、编辑、删除品牌；销售员只能查看（模板按 auth.isAdmin 隐藏维护入口）。
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { brandApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

// 登录状态仓库：模板里的 auth.isAdmin 决定显示“新增/编辑/删除”还是只读提示。
const auth = useAuthStore()
// 品牌列表，由后端返回。每项包含 id、brandName、unitPrice、categoryCode、categoryName、
// warrantyYears（质保年限）、commissionRatePercent（提成百分比）等字段。
const brands = ref([])
// 列表是否正在加载；初始为 true，接口返回后在 finally 中置为 false。为 true 时模板显示骨架卡片。
const loading = ref(true)
// 新增/编辑弹窗是否可见，与 el-dialog 的 v-model 双向绑定。
const dialogVisible = ref(false)
// 是否正在提交保存；为 true 时确认按钮显示 loading，同时阻止表单被重复提交。
const saving = ref(false)
// 当前正在编辑的品牌对象；null 表示新增模式，有值时表示编辑该品牌。
const editing = ref(null)
// el-form 组件实例引用，用来调用 validate() 触发表单校验、clearValidate() 清除提示。
const formRef = ref(null)

// 车型类别字典（前端展示配置）。code 与后端 categoryCode 一一对应；name 是中文名称；
// warranty 是质保年限，rate 是提成比例字符串（直接用于显示）；desc 是卡片说明；
// color / soft 是主色与浅底色，icon 是已全局注册的 Element Plus 图标组件名。
// 注意：这些值只用于展示与表单选择，真正的质保和提成由后端按类别计算后随品牌返回。
const categories = [
  { code: 'LUXURY', name: '豪华型', warranty: 5, rate: '2.00', desc: '旗舰车型，尊享更长质保与更高提成', color: '#c9954d', soft: '#f8eedb', icon: 'Trophy' },
  { code: 'FAMILY', name: '家用型', warranty: 4, rate: '1.50', desc: '主流家庭座驾，均衡质保与激励', color: '#3b8fa3', soft: '#e7f3f5', icon: 'House' },
  { code: 'ECONOMY', name: '经济型', warranty: 3, rate: '1.00', desc: '高性价比之选，轻享基础保障', color: '#7a74c9', soft: '#efedfb', icon: 'Sunny' }
]

// 表单数据：新增和编辑共用这一份响应式对象。
// brandName 品牌名称；unitPrice 指导价（数字或 null，交给 el-input-number 绑定）；categoryCode 车型类别编码，默认家用型。
const form = reactive({ brandName: '', unitPrice: null, categoryCode: 'FAMILY' })
// Element Plus 表单校验规则，键名与表单字段对应：
// required 表示必填，message 是校验失败时显示在输入框下方的提示，trigger 决定何时校验（blur 失焦时，change 值改变时）。
const rules = {
  brandName: [{ required: true, message: '请输入品牌名称', trigger: 'blur' }],
  unitPrice: [{ required: true, message: '请输入品牌单价', trigger: 'blur' }],
  categoryCode: [{ required: true, message: '请选择车型类别', trigger: 'change' }]
}

// 类别编码 → 类别配置对象的映射，例如 { LUXURY: {...}, FAMILY: {...}, ECONOMY: {...} }。
// 用映射代替每次遍历数组查找，模板里按 code 取颜色、图标时更直接。
const categoryMap = computed(() => Object.fromEntries(categories.map((c) => [c.code, c])))
// 当前表单选中的类别配置。找不到对应编码时回退到 categories[1]（家用型），
// 保证下方预览区始终能取到 color、soft、icon、desc 等字段而不会出错。
const selectedCategory = computed(() => categoryMap.value[form.categoryCode] || categories[1])
// 每个类别下的品牌数量。先给三个类别各置 0，再遍历品牌列表按 categoryCode 累加；
// brands 变化时计算属性自动重算，顶部三张类别卡片据此显示“N 个品牌”。
const brandCountByCategory = computed(() => {
  const counts = { LUXURY: 0, FAMILY: 0, ECONOMY: 0 }
  brands.value.forEach((b) => { counts[b.categoryCode] = (counts[b.categoryCode] || 0) + 1 })
  return counts
})

// 金额格式化：把任意值转成数字后保留两位小数并加千分位，空值按 0 处理，例如 259800 → "259,800.00"。
function money(value) {
  return Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

// 根据类别编码取展示配置（主色、浅底色）。遇到未知编码也回退到家用型，避免卡片样式取到 undefined。
function decoration(code) {
  return categoryMap.value[code] || categories[1]
}

// 加载品牌列表：无入参、无返回值，只更新 brands 与 loading 两个响应式状态。
// 无论成功失败都在 finally 中结束加载态，避免骨架屏一直停留。
async function load() {
  loading.value = true
  try {
    // 接口成功时直接得到后端拆包后的数组。
    brands.value = await brandApi.list()
  } catch (error) {
    // 优先显示 http.js 整理好的错误说明；没有时使用本页兜底文案。
    ElMessage.error(error.message || '品牌列表加载失败')
  } finally {
    loading.value = false
  }
}

// 把表单恢复成新增时的默认值，并清除上一次留下的校验红字。
// 可选链 ?. 保证表单组件尚未渲染时调用也不会报错。
function resetForm() {
  form.brandName = ''
  form.unitPrice = null
  form.categoryCode = 'FAMILY'
  formRef.value?.clearValidate()
}

// 打开“新增品牌”弹窗：先把 editing 置空（表示新增模式），重置表单后显示弹窗。
function openCreate() {
  editing.value = null
  resetForm()
  dialogVisible.value = true
}

// 打开“编辑品牌”弹窗：入参 brand 是列表中被点击的品牌对象。
// 保存它的引用以便提交时取 id，并把当前值复制进表单供修改；unitPrice 显式转成 Number 以匹配数字输入框的类型要求。
function openEdit(brand) {
  editing.value = brand
  form.brandName = brand.brandName
  form.unitPrice = Number(brand.unitPrice)
  form.categoryCode = brand.categoryCode
  dialogVisible.value = true
  formRef.value?.clearValidate()
}

// 保存表单：先做校验，再根据 editing 是否有值决定调用“更新”还是“新增”接口，成功后刷新列表。
// validate() 校验通过时 resolve，未通过时 reject；这里 catch 后直接 return，不继续提交。
async function save() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  // 表单规则只检查必填，这里再补一条业务校验：单价必须为正数，防止 0 或负数进入后端。
  if (!form.unitPrice || form.unitPrice <= 0) {
    ElMessage.warning('品牌单价必须大于 0')
    return
  }
  saving.value = true
  // 组装提交给后端的请求体：品牌名去掉首尾空格，价格与类别编码保持原值。
  const payload = { brandName: form.brandName.trim(), unitPrice: form.unitPrice, categoryCode: form.categoryCode }
  try {
    if (editing.value) {
      // 编辑：用正在编辑品牌的 id 更新原记录。
      await brandApi.update(editing.value.id, payload)
      ElMessage.success('品牌信息已更新')
    } else {
      // 新增：让后端创建记录并生成 id。
      await brandApi.create(payload)
      ElMessage.success('新品牌已创建')
    }
    // 保存成功后关闭弹窗并重新拉取列表，使质保、提成等后端计算字段与数据库保持一致。
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

// 删除品牌：入参是列表中的品牌对象。
// 第一步用 ElMessageBox.confirm 弹出二次确认，用户点取消时 Promise 会 reject，catch 后直接返回、不执行删除。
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
  // 确认后才真正请求删除接口；成功后提示并重新加载列表，失败（例如后端保护了已有销售记录的品牌）展示错误原因。
  try {
    await brandApi.remove(brand.id)
    ElMessage.success('品牌已删除')
    await load()
  } catch (error) {
    ElMessage.error(error.message || '删除失败')
  }
}

// 组件挂载到页面后自动执行一次 load，拉取品牌列表。
onMounted(load)
</script>

<template>
  <!-- 页面根容器：沿用全局 .page 的顶部留白，并加上 brands-page 作为本页作用域的标记类。 -->
  <div class="page brands-page">
    <!-- 页头：左侧是英文眉题、主标题和业务说明；右侧按角色显示只读提示或新增按钮。 -->
    <header class="page-head">
      <div>
        <div class="eyebrow"><span></span>BRAND PORTFOLIO</div>
        <h1>品牌与价格</h1>
        <p>统一维护品牌指导价与车型定位，质保年限、提成比例由车型类别自动决定。</p>
      </div>
      <div class="head-actions">
        <!-- 非管理员看到只读说明；管理员看到“新增品牌”按钮，点击执行 openCreate。 -->
        <span v-if="!auth.isAdmin" class="readonly-chip"><el-icon><View /></el-icon> 销售员仅可查看，管理员负责维护</span>
        <el-button v-if="auth.isAdmin" type="primary" @click="openCreate"><el-icon><Plus /></el-icon><span>新增品牌</span></el-button>
      </div>
    </header>

    <!-- 类别概览条：遍历 categories 渲染三张卡片，说明每类的质保年限、提成比例和当前品牌数量。 -->
    <section class="category-strip">
      <div v-for="cat in categories" :key="cat.code" class="category-tile">
        <!-- 图标底座：颜色取自类别配置；component 的 is 属性按字符串图标名动态渲染对应图标。 -->
        <div class="category-icon" :style="{ color: cat.color, background: cat.soft }"><el-icon :size="22"><component :is="cat.icon" /></el-icon></div>
        <div class="category-copy">
          <!-- 品牌数量来自计算属性 brandCountByCategory，没有该键时兜底显示 0。 -->
          <div><strong>{{ cat.name }}</strong><em>{{ brandCountByCategory[cat.code] || 0 }} 个品牌</em></div>
          <p>{{ cat.desc }}</p>
        </div>
        <!-- 类别规则：质保年限与提成比例来自静态字典，只做展示。 -->
        <div class="category-facts">
          <span><b>{{ cat.warranty }}</b> 年质保</span>
          <i></i>
          <span>提成 <b>{{ cat.rate }}%</b></span>
        </div>
      </div>
    </section>

    <!-- 内容三态之一：loading 为真时显示 5 个相同尺寸的骨架块，让加载过程保持页面高度稳定。 -->
    <div v-if="loading" class="brand-grid">
      <div v-for="i in 5" :key="i" class="brand-skeleton"></div>
    </div>
    <!-- 内容三态之二：加载完成但一个品牌都没有时，显示引导创建的空状态。 -->
    <div v-else-if="brands.length === 0" class="empty-box">
      <el-icon :size="34"><PriceTag /></el-icon>
      <h3>还没有维护任何品牌</h3>
      <p>新增品牌后就可以创建销售记录。</p>
    </div>
    <!-- 内容三态之三：有数据时渲染品牌卡片网格。:key="brand.id" 让 Vue 能精确识别每一张卡片；
         内联 style 注入两个自定义 CSS 变量，供卡片内部取主色与浅底色，并用序号乘以 0.055s 作为入场动画延迟。 -->
    <section v-else class="brand-grid">
      <article v-for="(brand, index) in brands" :key="brand.id" class="brand-card" :style="{ '--accent': decoration(brand.categoryCode).color, '--soft': decoration(brand.categoryCode).soft, animationDelay: `${index * 0.055}s` }">
        <!-- 右上角的大号序号水印：index 从 0 开始，加 1 后用 padStart(2, '0') 补成两位数字。 -->
        <div class="card-watermark font-display">{{ String(index + 1).padStart(2, '0') }}</div>
        <!-- 卡片头部：首字头像、品牌名与类别胶囊；只有管理员能看到编辑和删除按钮。 -->
        <div class="brand-top">
          <div class="brand-avatar">{{ brand.brandName.slice(0, 1) }}</div>
          <div class="brand-title">
            <h3>{{ brand.brandName }}</h3>
            <span class="category-pill"><i></i>{{ brand.categoryName }}</span>
          </div>
          <!-- 管理员操作区：编辑把当前品牌传给 openEdit；删除先由 remove 弹出二次确认。 -->
          <div v-if="auth.isAdmin" class="card-actions">
            <button title="编辑品牌" @click="openEdit(brand)"><el-icon><EditPen /></el-icon></button>
            <button class="danger" title="删除品牌" @click="remove(brand)"><el-icon><Delete /></el-icon></button>
          </div>
        </div>
        <!-- 指导价区：金额经过 money() 格式化为千分位、两位小数的字符串。 -->
        <div class="price-block">
          <small>当前指导价</small>
          <div><span>¥</span><strong class="font-display">{{ money(brand.unitPrice) }}</strong><em>/ 辆</em></div>
        </div>
        <div class="brand-line"></div>
        <!-- 政策区：质保年限与提成比例来自品牌数据（后端按车型类别计算后返回），不在前端自行推算。 -->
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
        <!-- 卡片脚注：提示改价只影响以后新增或更换品牌时记录的成交价快照。 -->
        <div class="brand-foot">
          <span><el-icon><Lock /></el-icon> 改价仅影响之后新增或更换品牌时的成交价快照</span>
        </div>
      </article>
    </section>

    <!-- 页面说明：列表非空时展示提成的计算口径（销售额 × 对应类别比例）。 -->
    <p v-if="brands.length" class="page-note"><el-icon><InfoFilled /></el-icon>预计提成 = 该品牌销售额 × 对应车型提成比例，由 Vehicle 抽象父类与不同子类多态计算。</p>

    <!-- 新增/编辑弹窗：v-model 控制显隐；标题随 editing 是否为空切换；禁止点击遮罩关闭，关闭时销毁内容以重置内部状态。 -->
    <el-dialog v-model="dialogVisible" :title="editing ? '编辑品牌信息' : '新增品牌'" width="540px" :close-on-click-modal="false" destroy-on-close>
      <!-- 表单：ref 供脚本校验，:model 绑定表单对象，:rules 绑定校验规则；submit.prevent 拦截回车提交并统一调用 save。 -->
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="save">
        <!-- 品牌名称：v-model 双向绑定 form.brandName，maxlength 限制最多 50 个字符。 -->
        <el-form-item label="品牌名称" prop="brandName">
          <el-input v-model="form.brandName" placeholder="例如：红旗" maxlength="50" size="large" />
        </el-form-item>
        <!-- 指导价：数字输入框只接受 0.01～9999999999.99，固定两位小数，步进按钮每次增减 1000。 -->
        <el-form-item label="当前销售指导价（元）" prop="unitPrice">
          <el-input-number v-model="form.unitPrice" :min="0.01" :max="9999999999.99" :precision="2" :step="1000" controls-position="right" placeholder="请输入单价" style="width: 100%" size="large" />
        </el-form-item>
        <!-- 车型类别：用普通按钮自绘三选一选择器，点击把对应编码写入 form.categoryCode；active 类标记当前选项。 -->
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
      <!-- 政策实时预览：随表单里的品牌名与所选类别变化，展示该类别对应的质保和提成规则；未填名称时显示“新品牌”。 -->
      <div class="policy-preview">
        <div class="policy-icon" :style="{ color: selectedCategory.color, background: selectedCategory.soft }"><el-icon :size="22"><component :is="selectedCategory.icon" /></el-icon></div>
        <div><strong>{{ form.brandName || '新品牌' }} · {{ selectedCategory.name }}</strong><p>{{ selectedCategory.desc }}；整车质保 {{ selectedCategory.warranty }} 年，销售提成 {{ selectedCategory.rate }}%。</p></div>
      </div>
      <!-- 弹窗底部：取消按钮直接关闭弹窗；确认按钮的 loading 跟随 saving，文字与操作随新增/编辑模式切换。 -->
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">{{ editing ? '保存修改' : '创建品牌' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
/* 页面与页头：顶部留白 34px；页头左右两端分布、底边对齐，左侧标题区与右侧操作区之间保持 24px 间距。 */
.page { padding-top: 34px; }
.page-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 24px; margin-bottom: 24px; }
/* 页头文字层级：金色英文眉题配一条渐隐短线；主标题使用展示字体和随视口缩放的 clamp 字号；说明文字为灰蓝色。 */
.eyebrow { display: flex; align-items: center; gap: 8px; color: #a4763d; font-family: var(--font-display); font-size: 10px; font-weight: 700; letter-spacing: .21em; }
.eyebrow span { width: 22px; height: 1px; background: linear-gradient(90deg, #b7874d, transparent); }
.page-head h1 { margin: 11px 0 8px; font-family: var(--font-display); font-size: clamp(30px, 3vw, 40px); font-weight: 700; color: #152238; letter-spacing: .02em; }
.page-head p { margin: 0; color: #7b8492; font-size: 13.5px; }
.head-actions { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; justify-content: flex-end; }
.head-actions .el-icon { margin-right: 5px; }
/* 只读提示胶囊：浅米色底配棕灰文字，仅用于告知销售员当前页面不可编辑。 */
.readonly-chip { display: inline-flex; align-items: center; gap: 6px; padding: 8px 13px; border-radius: 999px; font-size: 11.5px; color: #786a55; background: #f5efe4; }
/* 类别概览条：三列等宽网格，每格是一张浅纸色圆角卡片，图标、说明与规则横向排列。 */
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
/* 品牌卡片网格：桌面端三列等宽（minmax(0, 1fr) 防止长内容撑宽列），卡片间距 18px。 */
.brand-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 18px; }
/* 品牌卡片：暖白到浅米色渐变底、24px 大圆角、细边框与柔和投影；悬停上浮 5px 并加深投影；fadeUp 入场动画由行内 style 的 animationDelay 错开播放。 */
.brand-card { position: relative; padding: 23px 23px 0; border-radius: 24px; overflow: hidden; background: linear-gradient(155deg, #fffefb 0%, var(--paper) 60%, #f8f4ec 100%); border: 1px solid rgba(24,38,60,.075); box-shadow: 0 18px 42px rgba(21,34,54,.06); transition: transform .25s ease, box-shadow .25s ease; animation: fadeUp .5s both; }
.brand-card:hover { transform: translateY(-5px); box-shadow: 0 24px 50px rgba(21,34,54,.1); }
/* 卡片顶部彩色装饰条（取主色变量）与右上角圆形柔光（取浅底色变量），都只是背景装饰且不接收鼠标事件。 */
.brand-card::before { content: ""; position: absolute; left: 0; right: 0; top: 0; height: 4px; background: linear-gradient(90deg, var(--accent), transparent 85%); opacity: .9; }
.brand-card::after { content: ""; position: absolute; width: 170px; height: 170px; right: -65px; top: -70px; border-radius: 50%; background: radial-gradient(circle, var(--soft), transparent 68%); pointer-events: none; }
/* 卡片水印：右上角超大号浅色序号，pointer-events: none 使其不影响点击按钮。 */
.card-watermark { position: absolute; right: 19px; top: 47px; font-size: 68px; line-height: 1; font-weight: 700; color: rgba(25, 38, 58, .035); letter-spacing: -.04em; pointer-events: none; }
/* 卡片头部：头像（品牌名首字配类别主色渐变底）、品牌名与类别胶囊，右侧是管理员的两个图标按钮。 */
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
/* 价格区：小号灰色标签 + 金色货币符号 + 深色大号数字（clamp 随视口自适应）+ 单位，按文字基线对齐。 */
.price-block { position: relative; z-index: 1; margin-top: 25px; }
.price-block small { color: #8e98a7; font-size: 11px; letter-spacing: .04em; }
.price-block > div { display: flex; align-items: baseline; gap: 5px; margin-top: 4px; }
.price-block span { color: var(--accent); font-family: var(--font-display); font-size: 19px; font-weight: 600; }
.price-block strong { color: #16253b; font-size: clamp(28px, 2.35vw, 34px); font-weight: 700; letter-spacing: .005em; }
.price-block em { font-style: normal; font-size: 11px; color: #9aa2ad; margin-left: 3px; }
/* 一条从左向右渐隐的细分隔线，把价格与下方质保、提成两列信息分开。 */
.brand-line { height: 1px; margin: 21px 0 16px; background: linear-gradient(90deg, #e7e1d7, transparent); }
/* 政策规格区：两等分列，每列图标使用类别主色，说明为灰色小字，数值使用深色展示字体。 */
.brand-specs { position: relative; z-index: 1; display: grid; grid-template-columns: 1fr 1fr; gap: 10px; padding-bottom: 20px; }
.brand-specs > div { display: flex; align-items: center; gap: 9px; color: var(--accent); }
.brand-specs > div > div { display: flex; flex-direction: column; gap: 3px; }
.brand-specs small { color: #8b96a4; font-size: 10px; }
.brand-specs strong { color: #23344c; font-family: var(--font-display); font-size: 19px; line-height: 1; }
.brand-specs strong i { font-style: normal; font-size: 10.5px; font-weight: 500; color: #7e8a9a; }
/* 卡片底部脚注：浅米灰底的通栏提示条，左右负外边距让它延伸到卡片边缘。 */
.brand-foot { position: relative; z-index: 1; margin: 0 -23px; padding: 11px 23px; background: rgba(238, 232, 220, .5); border-top: 1px solid rgba(24,38,60,.055); color: #8892a0; font-size: 10px; display: flex; align-items: center; gap: 5px; }
.page-note { display: flex; align-items: center; gap: 6px; margin: 18px 3px 0; color: #8d95a0; font-size: 11.5px; }
/* 加载骨架：用左右移动的浅灰渐变模拟卡片，由 sk 关键帧循环驱动背景位置。 */
.brand-skeleton { height: 280px; border-radius: 24px; background: linear-gradient(110deg, #edeae4 30%, #f8f6f1 50%, #edeae4 70%); background-size: 220% 100%; animation: sk 1.5s infinite; }
@keyframes sk { to { background-position: -220% 0; } }
/* 空状态：居中纵向排列图标、标题与提示，使用浅纸色底与暖棕色图标。 */
.empty-box { display: flex; flex-direction: column; align-items: center; padding: 60px; border-radius: 24px; background: var(--paper); color: #a58b67; }
.empty-box h3 { margin: 13px 0 5px; color: #455368; font-family: var(--font-display); }
.empty-box p { margin: 0; color: #8e98a5; font-size: 12px; }
/* 弹窗内的类别选择器：三列等宽按钮，悬停或选中时边框变成该类别主色，选中项底色改为浅底色并带投影。 */
.category-picker { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; width: 100%; }
.category-picker button { display: flex; flex-direction: column; align-items: center; gap: 5px; padding: 14px 8px 12px; border-radius: 15px; background: #faf9f6; border: 1.5px solid #ebe7df; cursor: pointer; transition: all .2s ease; }
.category-picker button:hover { border-color: var(--accent); }
.category-picker button.active { border-color: var(--accent); background: var(--soft); box-shadow: 0 7px 16px color-mix(in srgb, var(--accent) 13%, transparent); }
.picker-icon { width: 34px; height: 34px; display: grid; place-items: center; border-radius: 10px; color: var(--accent); background: var(--soft); }
.category-picker button.active .picker-icon { background: rgba(255,255,255,.65); }
.category-picker strong { color: #26364c; font-size: 13px; }
.category-picker small { color: #8d97a5; font-size: 9.5px; }
/* 政策预览条：浅暖色底的小提示块，左侧是当前类别的彩色图标，右侧两行说明随表单选择实时更新。 */
.policy-preview { display: flex; gap: 11px; margin-top: 5px; padding: 14px 15px; border-radius: 15px; background: #fbf8f2; border: 1px solid #f0e9db; }
.policy-icon { width: 40px; height: 40px; flex: none; display: grid; place-items: center; border-radius: 12px; }
.policy-preview strong { color: #293a50; font-size: 13px; }
.policy-preview p { margin: 4px 0 0; color: #7e8998; font-size: 11.5px; line-height: 1.65; }
/* 响应式断点：≤1180px 品牌卡片改两列、类别条改单列并允许说明换行；≤760px 全部单列，页头与操作区改为左对齐纵向排列。 */
@media (max-width: 1180px) { .brand-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } .category-strip { grid-template-columns: 1fr; } .category-copy p { white-space: normal; } }
@media (max-width: 760px) { .page-head { flex-direction: column; align-items: flex-start; } .head-actions { justify-content: flex-start; } .brand-grid { grid-template-columns: 1fr; } .category-picker { grid-template-columns: 1fr; } }
</style>
