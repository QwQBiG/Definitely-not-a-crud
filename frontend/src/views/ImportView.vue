<script setup>
// 数据导入页面（管理员专属）：把 Excel 工作簿上传给后端，先做预检并逐行展示校验结果，
// 用户确认后再正式写入数据库。整个过程分为“选择工作簿 → 校验并预览 → 确认入库”三步。
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { importApi } from '@/api'

// 路由实例：导入完成后可跳转到销售记录页或驾驶舱。
const router = useRouter()
// 隐藏的原生文件输入框 DOM 元素；点击拖放区时通过它打开系统文件选择窗口。
const fileInput = ref(null)
// 当前选中的文件对象（浏览器原生 File）。null 表示还没有选择文件。
const file = ref(null)
// 是否有文件正拖在拖放区上方；控制拖放区的拖拽高亮与轻微放大反馈。
const dragging = ref(false)
// 预检接口返回的预览结果：包含 fileName、totalRows、validRows、invalidRows 以及逐行明细 rows。
const preview = ref(null)
// 正式导入接口返回的结果：包含批次号 batchId、读取总数、新增/更新/失败条数，以及失败明细 errors。
const result = ref(null)
// 当前正在进行的耗时操作：'' 空闲、'preview' 正在解析校验、'commit' 正在写入数据库。
// 用来禁用重复点击，并切换上传区图标、提示文字与按钮 loading。
const busy = ref('')
// 最近一次解析或导入失败的说明文字，显示在上传卡片底部的错误条中；开始新操作时清空。
const errorText = ref('')

// 当前步骤序号，由已有状态推导，而不是单独维护一份：有导入结果 → 3；有预览 → 2；只选了文件 → 1；都没有 → 0。
// 模板中的步骤条根据它决定哪一步高亮（active）、哪些步骤打勾（done）以及进度线宽度。
const step = computed(() => (result.value ? 3 : preview.value ? 2 : file.value ? 1 : 0))
// 是否允许点击“确认导入”：必须已有预检结果、至少有一条校验通过的数据（validRows > 0），并且当前没有其它操作在进行。
const canCommit = computed(() => preview.value && preview.value.validRows > 0 && !busy.value)
// 所选文件的可读大小：没有文件返回空字符串；小于 1MB 用 KB（保留 1 位小数），否则用 MB（保留 2 位小数）。
const fileSize = computed(() => {
  if (!file.value) return ''
  const bytes = file.value.size
  return bytes < 1024 * 1024 ? `${(bytes / 1024).toFixed(1)} KB` : `${(bytes / 1024 / 1024).toFixed(2)} MB`
})

// 预览表格里的金额格式化：null / undefined 显示破折号“—”（后端未解析出价格），否则保留两位小数并加千分位。
function money(value) {
  if (value === null || value === undefined) return '—'
  return Number(value).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

// 打开系统文件选择框：只有在没有解析/入库任务进行时才允许，避免中途替换文件造成状态混乱。
function openPicker() {
  if (!busy.value) fileInput.value?.click()
}

// 文件输入框的 change 事件处理：取用户选中的第一个文件；随后立即把输入框的 value 置空，
// 这样即使用户再次选择同一个文件，浏览器也会重新触发 change 事件。有文件就交给 selectFile 统一校验。
function onInputChange(event) {
  const picked = event.target.files?.[0]
  event.target.value = ''
  if (picked) selectFile(picked)
}

// 文件拖放结束（drop 事件）：先取消拖拽高亮；忙碌时忽略；取第一个被拖入的文件交给 selectFile。
// event.dataTransfer?.files 在非拖放场景可能为空，所以使用可选链。
function onDrop(event) {
  dragging.value = false
  if (busy.value) return
  const dropped = event.dataTransfer?.files?.[0]
  if (dropped) selectFile(dropped)
}

// 选定文件后的统一入口：依次检查扩展名、大小上限、是否为空文件，任一不满足就给出警告并返回。
// 校验通过后记录文件、清掉旧的预览与结果（避免展示上一次的文件信息），并自动调用 runPreview 开始预检。
async function selectFile(picked) {
  errorText.value = ''
  if (!picked.name.toLowerCase().endsWith('.xlsx')) {
    ElMessage.warning('请选择 .xlsx 格式的 Excel 文件')
    return
  }
  if (picked.size > 10 * 1024 * 1024) {
    ElMessage.warning('文件不能超过 10MB')
    return
  }
  if (picked.size === 0) {
    ElMessage.warning('所选文件是空文件')
    return
  }
  file.value = picked
  preview.value = null
  result.value = null
  await runPreview()
}

// 调用预检接口：把当前文件交给后端解析校验，不写入数据库。
// 输入无（从 file 读取），输出无；成功后把返回值写入 preview，并按无效行数给出不同提示；
// 失败时清空 preview、记录错误文案并弹出错误消息；finally 一定恢复 busy 为空闲。
async function runPreview() {
  if (!file.value) return
  busy.value = 'preview'
  errorText.value = ''
  try {
    preview.value = await importApi.preview(file.value)
    if (preview.value.invalidRows > 0) {
      ElMessage.warning(`文件已解析：${preview.value.validRows} 行有效，${preview.value.invalidRows} 行需要修正`)
    } else {
      ElMessage.success(`文件校验通过，共 ${preview.value.totalRows} 条有效销售数据`)
    }
  } catch (error) {
    preview.value = null
    errorText.value = error.message || '文件解析失败'
    ElMessage.error(errorText.value)
  } finally {
    busy.value = ''
  }
}

// 确认入库：把当前文件再次提交给后端，由后端在事务中写入通过校验的记录。
// 只有已有文件、已有预检结果且当前不忙碌时才执行。成功把返回值写入 result 并按失败行数提示；
// 失败只记录错误消息、保留当前预览，用户修正文件后可重新选择或再次尝试；finally 恢复忙碌状态。
async function commit() {
  if (!file.value || !preview.value || busy.value) return
  busy.value = 'commit'
  errorText.value = ''
  try {
    result.value = await importApi.commit(file.value)
    if (result.value.failedRows > 0) {
      ElMessage.warning(`导入完成：新增 ${result.value.insertedRows} 条，更新 ${result.value.updatedRows} 条，失败 ${result.value.failedRows} 条`)
    } else {
      ElMessage.success(`导入成功：新增 ${result.value.insertedRows} 条，更新 ${result.value.updatedRows} 条`)
    }
  } catch (error) {
    errorText.value = error.message || '导入失败'
    ElMessage.error(errorText.value)
  } finally {
    busy.value = ''
  }
}

// 清空全部导入相关状态，回到最初的“选择工作簿”步骤，便于继续导入下一个文件。
function resetAll() {
  file.value = null
  preview.value = null
  result.value = null
  errorText.value = ''
  busy.value = ''
}
</script>

<template>
  <!-- 页面根容器：沿用全局 .page 的顶部留白，并加 import-page 作为本页标记类。 -->
  <div class="page import-page">
    <!-- 页头：左侧是英文眉题、标题与导入流程说明；右侧提示这是管理员专属的一次性事务操作。 -->
    <header class="page-head">
      <div>
        <div class="eyebrow"><span></span>DATA INGESTION</div>
        <h1>数据导入</h1>
        <p>读取标准汽车销量工作簿，先解析校验、逐行预览，再确认写入 MySQL。</p>
      </div>
      <div class="secure-note"><span class="secure-icon"><el-icon><Lock /></el-icon></span><div><strong>管理员专属操作</strong><small>一次导入一个事务，意外失败全部回滚</small></div></div>
    </header>

    <!-- 步骤条：遍历三个步骤名称，index 为 0～2；step 大于 index 表示该步已完成（显示对勾），
         等于 index 表示当前步骤（高亮）。底部进度线由 step 映射到 0% / 50% / 100% 三个宽度。 -->
    <section class="stepper">
      <div v-for="(label, index) in ['选择工作簿', '校验并预览', '确认入库']" :key="label" class="step-item" :class="{ active: step === index, done: step > index }">
        <span class="step-num"><el-icon v-if="step > index"><Check /></el-icon><template v-else>{{ index + 1 }}</template></span>
        <div><small>STEP 0{{ index + 1 }}</small><strong>{{ label }}</strong></div>
      </div>
      <div class="stepper-line"><i :style="{ width: step === 0 ? '0%' : step === 1 ? '50%' : '100%' }"></i></div>
    </section>

    <!-- 上半区两列布局：左侧上传工作簿，右侧是静态的工作簿格式说明与基准数值。 -->
    <div class="top-grid">
      <!-- 上传卡片（深色底）：标题、隐藏文件输入框、可点击也可拖放的上传区、已选文件栏与错误提示。 -->
      <section class="upload-card">
        <div class="upload-ambient"></div>
        <div class="upload-title">
          <span class="mini-label">EXCEL WORKBOOK · .XLSX</span>
          <h2>上传全年销量统计表</h2>
          <p>拖入文件或点击浏览，系统会读取“汽车销售情况表”和“销售单价”两个工作表。</p>
        </div>
        <!-- 真正的文件输入框被 CSS 隐藏，accept=".xlsx" 限制系统文件选择器只显示 xlsx 文件；
             选择变化时由 onInputChange 接管。 -->
        <input ref="fileInput" type="file" accept=".xlsx" class="hidden-input" @change="onInputChange" />
        <!-- 拖放区：同时充当按钮（role="button"、tabindex="0"，支持回车打开选择框）与拖放目标。
             dragging / hasFile / busy 三个状态类控制高亮和图标；dragover、dragleave、drop 上的 .prevent
             阻止浏览器默认的“打开/预览文件”行为，交由 onDrop 读取文件。 -->
        <div
          class="drop-zone"
          :class="{ dragging, hasFile: !!file, busy: busy === 'preview' }"
          role="button"
          tabindex="0"
          @click="openPicker"
          @keyup.enter="openPicker"
          @dragover.prevent="dragging = true"
          @dragleave.prevent="dragging = false"
          @drop.prevent="onDrop"
        >
          <!-- 上传区装饰：两层呼吸圆环 + 中央图标底座；图标随状态在“加载中 / 已选文件 / 等待上传”之间切换。 -->
          <div class="drop-art">
            <div class="art-ring ring-a"></div>
            <div class="art-ring ring-b"></div>
            <div class="art-icon"><el-icon :size="36"><component :is="busy === 'preview' ? 'Loading' : file ? 'DocumentChecked' : 'UploadFilled'" /></el-icon></div>
          </div>
          <!-- 上传区文案三态：正在预检时显示解析说明；已选文件时显示文件名与大小；否则显示拖放/点击提示。 -->
          <template v-if="busy === 'preview'">
            <strong>正在解析工作簿并逐行校验…</strong>
            <span>正在读取销量明细、匹配品牌单价、计算销售额</span>
          </template>
          <template v-else-if="file">
            <strong class="file-name">{{ file.name }}</strong>
            <span>{{ fileSize }} · 点击或拖入其它文件可重新选择</span>
          </template>
          <template v-else>
            <strong>将 Excel 文件拖到此处，或 <em>点击选择文件</em></strong>
            <span>支持标准 .xlsx 工作簿，文件大小不超过 10MB</span>
          </template>
        </div>
        <!-- 已选文件栏：只在有文件且尚未导入完成时显示；点击“重新校验”调用 runPreview，
             .stop 阻止事件冒泡，按钮忙碌时禁用；文字随 busy 在“重新校验 / 解析中…”之间切换。 -->
        <div v-if="file && !result" class="upload-foot">
          <span><el-icon><CircleCheckFilled /></el-icon> 已选择：{{ file.name }}</span>
          <button :disabled="!!busy" @click.stop="runPreview"><el-icon><Refresh /></el-icon>{{ busy === 'preview' ? '解析中…' : '重新校验' }}</button>
        </div>
        <!-- 错误条：只要 errorText 非空就显示最近一次解析或导入失败的原因。 -->
        <div v-if="errorText" class="upload-error"><el-icon><WarningFilled /></el-icon><span>{{ errorText }}</span></div>
      </section>

      <!-- 右侧说明卡片：静态的工作簿规范（工作表名、列顺序、季度写法、单价匹配、幂等更新规则）与基准核对值。
           这里的数字是写死的展示说明，不是根据当前上传文件实时计算的结果。 -->
      <aside class="guide-card">
        <span class="mini-label dark">WORKBOOK SPECIFICATION</span>
        <h2>工作簿格式约定</h2>
        <div class="guide-list">
          <div class="guide-item">
            <span class="guide-no">01</span>
            <div><strong>汽车销售情况表</strong><p>表头依次为：编号、地区、季度、品牌名称、销售量。季度写成“1季度”～“4季度”。</p></div>
          </div>
          <div class="guide-item">
            <span class="guide-no">02</span>
            <div><strong>销售单价</strong><p>从第 3 行起，B 列为品牌名称、C 列为对应单价，用于匹配每条记录的成交价。</p></div>
          </div>
          <div class="guide-item">
            <span class="guide-no">03</span>
            <div><strong>自动计算与幂等更新</strong><p>销售额 = 销售量 × 单价；记录编号已存在则更新，新编号则新增，重复导入不会产生重复数据。</p></div>
          </div>
        </div>
        <div class="guide-baseline">
          <div><small>原始附件行数</small><strong class="font-display">80</strong></div>
          <i></i>
          <div><small>销量核对值</small><strong class="font-display">57,720</strong></div>
          <i></i>
          <div><small>销售额核对值</small><strong class="font-display">72.62 亿</strong></div>
        </div>
      </aside>
    </div>

    <!-- 预检结果区：只有在已有预览且尚未正式导入时出现，由 result-slide 过渡动画包裹。 -->
    <transition name="result-slide">
      <section v-if="preview && !result" class="preview-card">
        <!-- 预览头部：左侧显示预览标题与文件名，右侧依次是总行数、校验通过数、需要修正数三个指标和确认导入按钮。 -->
        <div class="preview-head">
          <div>
            <span class="mini-label dark">PRE-IMPORT CHECK</span>
            <h2>导入预览 <small>{{ preview.fileName }}</small></h2>
          </div>
          <div class="preview-stats">
            <div><small>总行数</small><strong>{{ preview.totalRows }}</strong></div>
            <div class="ok"><small>校验通过</small><strong>{{ preview.validRows }}</strong></div>
            <div :class="{ bad: preview.invalidRows > 0 }"><small>需要修正</small><strong>{{ preview.invalidRows }}</strong></div>
            <!-- 确认按钮：loading 跟随 busy === 'commit'，无有效数据或正在忙碌时禁用；文字里的有效数据条数来自 preview.validRows。 -->
            <el-button type="primary" size="large" :loading="busy === 'commit'" :disabled="!canCommit" @click="commit">
              <el-icon v-if="busy !== 'commit'"><Upload /></el-icon>
              {{ busy === 'commit' ? '正在写入数据库…' : `确认导入 ${preview.validRows} 条有效数据` }}
            </el-button>
          </div>
        </div>
        <!-- 有无效行时的补充说明：提示确认导入只会写入通过校验的记录，可修正原文件后重新上传。 -->
        <div v-if="preview.invalidRows > 0" class="preview-warning"><el-icon><WarningFilled /></el-icon>有 {{ preview.invalidRows }} 行未通过校验，确认导入时只会写入通过校验的记录；修正原文件后可重新上传。</div>
        <!-- 行级预览表：外层容器负责横向滚动与最大高度；表头固定吸顶，数据行遍历 preview.rows，以 Excel 行号作为 key。 -->
        <div class="preview-table-wrap">
          <table class="preview-table">
            <thead>
              <tr><th>Excel 行号</th><th>编号</th><th>地区</th><th>季度</th><th>品牌</th><th class="right">销售量（辆）</th><th class="right">成交单价（元）</th><th class="right">销售额（元）</th><th>校验状态</th></tr>
            </thead>
            <tbody>
              <!-- 每个数据行：!row.valid 时挂 invalid 类显示浅红底；空字段用“—”兜底；
                   salesQuantity 使用空值合并 ??，保证数值 0 仍会显示为 0 而不是破折号；
                   quarter 为真时在数字后拼“季度”；状态列按 row.valid 切换绿色通过或红色失败图标，并显示后端返回的 message。 -->
              <tr v-for="row in preview.rows" :key="row.rowNumber" :class="{ invalid: !row.valid }">
                <td><span class="row-number">{{ row.rowNumber }}</span></td>
                <td><b class="mono">{{ row.recordNo || '—' }}</b></td>
                <td>{{ row.region || '—' }}</td>
                <td>{{ row.quarter ? row.quarter + '季度' : '—' }}</td>
                <td>{{ row.brandName || '—' }}</td>
                <td class="right tabular-nums">{{ row.salesQuantity ?? '—' }}</td>
                <td class="right tabular-nums">{{ money(row.unitPrice) }}</td>
                <td class="right tabular-nums strong">{{ money(row.salesAmount) }}</td>
                <td>
                  <span class="status-pill" :class="row.valid ? 'pass' : 'fail'"><el-icon><component :is="row.valid ? 'CircleCheckFilled' : 'CircleCloseFilled'" /></el-icon>{{ row.message }}</span>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
    </transition>

    <!-- 导入完成区：只有在 result 存在时出现，同样由 result-slide 过渡包裹。 -->
    <transition name="result-slide">
      <section v-if="result" class="result-card">
        <!-- 顶部装饰光晕、结果徽章与标题：failedRows 大于 0 时徽章改为暖金 partial 样式、图标换成警告、标题说明部分行未写入；否则显示成功对勾。 -->
        <div class="result-burst"></div>
        <div class="result-badge" :class="{ partial: result.failedRows > 0 }">
          <el-icon :size="36"><component :is="result.failedRows > 0 ? 'WarningFilled' : 'Select'" /></el-icon>
        </div>
        <span class="mini-label">IMPORT COMPLETED</span>
        <h2>{{ result.failedRows > 0 ? '导入已完成，部分行未写入' : '数据导入完成' }}</h2>
        <p>文件“{{ result.fileName }}”的数据已写入 MySQL，驾驶舱与销售记录已同步更新。</p>
        <!-- 结果指标：读取总行数、新增记录（绿）、更新记录（蓝）、失败记录（有失败时变红）、导入批次号（金）。 -->
        <div class="result-numbers">
          <div><small>读取总行数</small><strong class="font-display">{{ result.totalRows }}</strong></div>
          <div class="insert"><small>新增记录</small><strong class="font-display">{{ result.insertedRows }}</strong></div>
          <div class="update"><small>更新记录</small><strong class="font-display">{{ result.updatedRows }}</strong></div>
          <div :class="{ failure: result.failedRows > 0 }"><small>失败记录</small><strong class="font-display">{{ result.failedRows }}</strong></div>
          <div class="batch"><small>导入批次号</small><strong class="font-display">#{{ result.batchId }}</strong></div>
        </div>
        <!-- 失败明细：errors 非空时逐条列出失败原因，列表区域可滚动。 -->
        <div v-if="result.errors && result.errors.length" class="result-errors">
          <strong><el-icon><WarningFilled /></el-icon> 失败明细</strong>
          <ul><li v-for="(msg, index) in result.errors" :key="index">{{ msg }}</li></ul>
        </div>
        <!-- 后续操作：继续导入调用 resetAll 清空状态；另外两个按钮用 router.push 跳转到销售记录或驾驶舱。 -->
        <div class="result-actions">
          <el-button size="large" @click="resetAll"><el-icon><RefreshLeft /></el-icon>继续导入文件</el-button>
          <el-button type="primary" size="large" @click="router.push('/sales')"><el-icon><Tickets /></el-icon>查看销售记录</el-button>
          <el-button size="large" @click="router.push('/dashboard')"><el-icon><DataAnalysis /></el-icon>返回数据驾驶舱</el-button>
        </div>
      </section>
    </transition>
  </div>
</template>

<style scoped>
/* 页面与页头：顶部留白 34px；页头左右分布、底边对齐，左侧是标题说明，右侧是管理员专属提示。 */
.page { padding-top: 34px; }
.page-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 24px; margin-bottom: 24px; }
/* 页头文字层级：金色英文眉题配渐隐短线，主标题为展示字体与 clamp 自适应字号，说明文字为灰蓝色小字。 */
.eyebrow { display: flex; align-items: center; gap: 8px; color: #a4763d; font-family: var(--font-display); font-size: 10px; font-weight: 700; letter-spacing: .21em; }
.eyebrow span { width: 22px; height: 1px; background: linear-gradient(90deg, #b7874d, transparent); }
.page-head h1 { margin: 11px 0 8px; font-family: var(--font-display); font-size: clamp(30px, 3vw, 40px); font-weight: 700; color: #152238; letter-spacing: .02em; }
.page-head p { margin: 0; color: #7b8492; font-size: 13.5px; }
/* 管理员专属提示：半透明白底圆角提示块，左侧是暖金底锁形图标，右侧两行说明事务回滚特性。 */
.secure-note { display: flex; align-items: center; gap: 10px; padding: 10px 15px; border-radius: 15px; background: rgba(255,255,255,.55); border: 1px solid rgba(24,38,60,.07); }
.secure-icon { width: 34px; height: 34px; display: grid; place-items: center; border-radius: 10px; color: #916d3e; background: #f4ead8; }
.secure-note div { display: flex; flex-direction: column; gap: 2px; }
.secure-note strong { font-size: 12px; color: #34445b; }
.secure-note small { font-size: 10px; color: #8e98a6; }
/* 卡片小标签：默认使用半透明金色英文小型大写字，.dark 变体改用暖棕色，以便在浅色卡片上保持清晰。 */
.mini-label { display: block; font-family: var(--font-display); font-size: 9px; font-weight: 600; letter-spacing: .2em; color: rgba(232,192,120,.72); }
.mini-label.dark { color: #a4763d; }
/* 步骤条：纸白底圆角卡片内均分三列显示步骤；绝对定位的 stepper-line 是从第一步贯穿到第三步的灰色轨道，内部 i 的宽度随当前步骤变化并由金色渐变填充。 */
.stepper { position: relative; display: grid; grid-template-columns: repeat(3, 1fr); gap: 20px; margin-bottom: 20px; padding: 16px 24px; border-radius: 18px; background: var(--paper); border: 1px solid rgba(24,38,60,.07); box-shadow: 0 10px 28px rgba(21,34,54,.04); }
.stepper-line { position: absolute; left: calc(16.66% + 20px); right: calc(16.66% + 20px); top: 35px; height: 2px; background: #ebe6dc; border-radius: 99px; }
.stepper-line i { display: block; height: 100%; border-radius: inherit; background: linear-gradient(90deg, #d4a55d, #e8c078); transition: width .45s cubic-bezier(.22,1,.36,1); }
.step-item { position: relative; z-index: 1; display: flex; align-items: center; gap: 10px; justify-content: center; }
.step-num { width: 34px; height: 34px; display: grid; place-items: center; border-radius: 50%; font-family: var(--font-display); font-size: 12px; font-weight: 700; color: #8b96a5; background: #f1eee7; border: 2px solid #e6e0d4; transition: all .25s ease; }
.step-item > div { display: flex; flex-direction: column; gap: 2px; }
.step-item small { font-family: var(--font-display); font-size: 8px; letter-spacing: .14em; color: #a0a7b0; }
.step-item strong { font-size: 12.5px; color: #7c8796; }
/* 步骤状态配色：当前步骤的圆形数字使用金色渐变底并带投影，已完成步骤变为青绿色实心圆配白色对勾，未开始的步骤保持浅灰。 */
.step-item.active .step-num { color: #22180a; background: linear-gradient(145deg, #ffe7ab, #d6a35b); border-color: #f2d497; box-shadow: 0 6px 16px rgba(201,149,77,.28); }
.step-item.active small { color: #a67b46; }
.step-item.active strong { color: #1e2d43; }
.step-item.done .step-num { color: #fff; background: #2c967e; border-color: #2c967e; }
/* 上半区两列布局：左侧上传卡片占较大宽度（最小 0，可收缩），右侧说明卡片最小 320px；两列间距 18px。 */
.top-grid { display: grid; grid-template-columns: minmax(0, 1.25fr) minmax(320px, .75fr); gap: 18px; }
/* 上传卡片：深蓝黑渐变底配左上角蓝色光晕，文字为浅色；内部另有淡金色径向装饰光斑，均为背景层不参与交互。 */
.upload-card { position: relative; padding: 28px 30px 24px; border-radius: 24px; overflow: hidden; color: #eef3fb; background: radial-gradient(650px 280px at 15% 0%, rgba(58,98,157,.45), transparent 68%), linear-gradient(150deg, #12213a, #09111f); border: 1px solid rgba(232,192,120,.15); box-shadow: 0 22px 48px rgba(11,25,47,.18); }
.upload-ambient { position: absolute; right: -80px; top: -100px; width: 320px; height: 320px; border-radius: 50%; background: radial-gradient(circle, rgba(232,192,120,.18), transparent 68%); pointer-events: none; }
.upload-title { position: relative; z-index: 1; margin-bottom: 20px; }
.upload-title h2 { margin: 9px 0 7px; font-family: var(--font-display); font-size: 23px; font-weight: 650; letter-spacing: .025em; }
.upload-title p { margin: 0; color: rgba(188,206,232,.58); font-size: 12px; line-height: 1.7; }
.hidden-input { display: none; }
/* 拖放区：虚线金色边框的圆角区域，内容纵向居中；悬停、键盘聚焦或正在拖入（dragging）时边框变亮、底色和阴影加重，拖入时还会轻微放大。 */
.drop-zone { position: relative; z-index: 1; display: flex; flex-direction: column; align-items: center; justify-content: center; min-height: 225px; padding: 22px; border-radius: 19px; border: 1.5px dashed rgba(232,192,120,.34); background: rgba(255,255,255,.028); cursor: pointer; text-align: center; transition: all .25s ease; outline: none; }
.drop-zone:hover, .drop-zone:focus-visible, .drop-zone.dragging { border-color: #f0c980; background: rgba(232,192,120,.065); box-shadow: inset 0 0 40px rgba(232,192,120,.045); }
.drop-zone.dragging { transform: scale(1.008); }
.drop-art { position: relative; width: 84px; height: 84px; display: grid; place-items: center; margin-bottom: 12px; }
.art-ring { position: absolute; inset: 0; border-radius: 50%; border: 1px solid rgba(232,192,120,.2); }
.ring-a { animation: pulseRing 2.6s ease-in-out infinite; }
.ring-b { inset: 8px; border-color: rgba(232,192,120,.3); animation: pulseRing 2.6s .4s ease-in-out infinite; }
@keyframes pulseRing { 0%, 100% { transform: scale(.96); opacity: .45; } 50% { transform: scale(1.06); opacity: 1; } }
/* 上传图标底座：金色渐变圆角方块；当外层带有 busy 类（正在解析预览）时，内部加载图标应用全局 spin 动画持续旋转。 */
.art-icon { position: relative; z-index: 1; width: 56px; height: 56px; display: grid; place-items: center; border-radius: 17px; color: #201607; background: linear-gradient(145deg, #ffe7a9, #d7a258); box-shadow: 0 12px 26px rgba(201,149,77,.28); }
.busy .art-icon .el-icon { animation: spin 1s linear infinite; }
.drop-zone strong { color: #f5f7fb; font-size: 14px; font-weight: 600; letter-spacing: .02em; }
.drop-zone strong em { font-style: normal; color: #f1cc83; }
.drop-zone > span { margin-top: 7px; color: rgba(174,194,222,.5); font-size: 11.5px; }
.file-name { max-width: 90%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #f6dd9f !important; }
/* 已选文件栏与错误条：前者横向显示文件名与“重新校验”文字按钮，禁用时半透明；后者是半透明红底、浅红字的错误提示。 */
.upload-foot { position: relative; z-index: 1; display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-top: 15px; color: rgba(179,198,225,.6); font-size: 11px; }
.upload-foot span { display: flex; align-items: center; gap: 5px; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.upload-foot span .el-icon { color: #5ed2b5; flex: none; }
.upload-foot button { border: 0; background: transparent; color: #e5c585; font-size: 11px; cursor: pointer; display: inline-flex; align-items: center; gap: 4px; padding: 4px 6px; border-radius: 7px; }
.upload-foot button:hover { background: rgba(232,192,120,.1); }
.upload-foot button:disabled { opacity: .5; cursor: wait; }
.upload-error { position: relative; z-index: 1; display: flex; align-items: flex-start; gap: 7px; margin-top: 13px; padding: 10px 12px; border-radius: 11px; color: #ffc5c5; background: rgba(214,91,91,.13); border: 1px solid rgba(214,91,91,.22); font-size: 12px; }
/* 工作簿格式说明卡片：纸白底大圆角，内部编号、标题、段落与底部基准数值条纵向排列；基准条使用浅暖色底和细分隔线。 */
.guide-card { padding: 28px 26px 22px; border-radius: 24px; background: var(--paper); border: 1px solid rgba(24,38,60,.07); box-shadow: 0 16px 38px rgba(21,34,54,.05); }
.guide-card h2 { margin: 9px 0 18px; font-family: var(--font-display); font-size: 22px; color: #18263a; }
.guide-list { display: flex; flex-direction: column; gap: 17px; }
.guide-item { display: flex; gap: 12px; }
.guide-no { flex: none; width: 30px; height: 30px; display: grid; place-items: center; border-radius: 10px; font-family: var(--font-display); font-size: 10px; font-weight: 700; color: #9a6d36; background: #f6ecdc; }
.guide-item strong { display: block; color: #26364d; font-size: 13px; margin-bottom: 4px; }
.guide-item p { margin: 0; color: #7f8a99; font-size: 11.5px; line-height: 1.72; }
.guide-baseline { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-top: 22px; padding: 13px 14px; border-radius: 14px; background: #f8f5ef; border: 1px solid #eee7da; }
.guide-baseline > i { width: 1px; height: 26px; background: #e8e0d2; }
.guide-baseline div { display: flex; flex-direction: column; gap: 3px; }
.guide-baseline small { font-size: 9px; color: #939ba6; white-space: nowrap; }
.guide-baseline strong { color: #745328; font-size: 15px; font-weight: 700; white-space: nowrap; }
/* 预览卡片与结果卡片共用的外表面：纸白底、24px 圆角、细边框和柔和投影，与上方内容保持 18px 间距。 */
.preview-card, .result-card { margin-top: 18px; padding: 25px 26px; border-radius: 24px; background: var(--paper); border: 1px solid rgba(24,38,60,.07); box-shadow: 0 16px 40px rgba(21,34,54,.055); }
/* 预览头部：左侧标题与文件名，右侧指标块和确认按钮；空间不足时自动换行，整体底部对齐。 */
.preview-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 20px; flex-wrap: wrap; margin-bottom: 16px; }
.preview-head h2 { margin: 7px 0 0; font-family: var(--font-display); font-size: 22px; color: #18263a; }
.preview-head h2 small { font-family: var(--font-ui); font-size: 11.5px; font-weight: 400; color: #8c96a4; margin-left: 8px; }
/* 预览指标：总行数、校验通过、需要修正三块小卡片横向排列；“校验通过”块固定浅绿底绿字，“需要修正”块在有无效行时变浅红底红字；确认按钮紧跟在右侧。 */
.preview-stats { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.preview-stats > div { min-width: 79px; padding: 8px 12px; border-radius: 12px; background: #f6f4ef; text-align: center; }
.preview-stats small { display: block; font-size: 9.5px; color: #8d96a3; margin-bottom: 2px; }
.preview-stats strong { font-family: var(--font-display); font-size: 19px; color: #314057; }
.preview-stats .ok { background: #edf8f4; } .preview-stats .ok strong { color: #1f9878; }
.preview-stats .bad { background: #fdf0f0; } .preview-stats .bad strong { color: #c95252; }
.preview-stats .el-button { margin-left: 6px; height: 43px; border-radius: 12px; padding: 0 17px; }
.preview-stats .el-button .el-icon { margin-right: 5px; }
/* 预览警示条：浅暖红底配棕红色小字，用于说明无效行只跳过不写入。 */
.preview-warning { display: flex; align-items: center; gap: 7px; padding: 10px 13px; margin-bottom: 13px; border-radius: 11px; color: #95645b; background: #fdf3ef; border: 1px solid #fae3d9; font-size: 11.5px; }
/* 预览表格容器：限制最大高度并允许滚动，圆角边框；表格本身最小宽度 1000px，列多时可横向滚动，表头吸顶，无效行整行显示浅红底，金额与状态列使用不同颜色强调。 */
.preview-table-wrap { overflow: auto; max-height: 460px; border: 1px solid #eeeae2; border-radius: 14px; }
.preview-table { width: 100%; border-collapse: collapse; min-width: 1000px; font-size: 12px; }
.preview-table th { position: sticky; top: 0; z-index: 1; padding: 12px 13px; text-align: left; background: #f4f2ed; color: #697586; font-size: 10.5px; letter-spacing: .035em; font-weight: 600; white-space: nowrap; }
.preview-table td { padding: 11px 13px; border-top: 1px solid #f0ede6; color: #344258; white-space: nowrap; }
.preview-table tbody tr:hover { background: #fcfaf6; }
.preview-table .invalid { background: #fff8f6; }
.preview-table .invalid:hover { background: #fff4f1; }
.preview-table .right { text-align: right; }
.preview-table .strong { font-weight: 650; color: #1c2c44; }
.row-number { display: inline-grid; place-items: center; width: 26px; height: 26px; border-radius: 8px; color: #7e8998; background: #f1eee8; font-family: var(--font-display); font-size: 10px; }
.mono { font-family: Consolas, monospace; color: #8a6434; font-weight: 600; }
/* 校验状态文字：通过为青绿色，失败为红色，前面配对应的小图标。 */
.status-pill { display: inline-flex; align-items: center; gap: 4px; font-size: 10.5px; font-weight: 600; }
.status-pill.pass { color: #1e9274; } .status-pill.fail { color: #c74e4e; }
/* 导入结果卡片：在共用卡片样式上居中排版并隐藏装饰溢出；顶部有淡金色光晕、成功或部分成功的徽章，下面依次是标题、说明、五格统计、失败明细与操作按钮。 */
.result-card { position: relative; overflow: hidden; text-align: center; padding: 39px 28px 34px; }
.result-burst { position: absolute; left: 50%; top: -170px; width: 520px; height: 320px; transform: translateX(-50%); background: radial-gradient(ellipse, rgba(232,192,120,.22), transparent 68%); pointer-events: none; }
/* 结果徽章：全部成功时为青绿渐变底配深绿图标；存在失败行时追加 partial 类，改为暖金渐变底配棕色图标。 */
.result-badge { position: relative; width: 74px; height: 74px; margin: 0 auto 15px; display: grid; place-items: center; border-radius: 24px; color: #166c58; background: linear-gradient(145deg, #d6f4e9, #a8e3d2); box-shadow: 0 15px 30px rgba(43,159,132,.2); }
.result-badge.partial { color: #8e5c1e; background: linear-gradient(145deg, #fcedc7, #f1d28e); }
.result-card h2 { margin: 8px 0 7px; font-family: var(--font-display); font-size: 27px; color: #18273c; }
.result-card > p { margin: 0; color: #808b9b; font-size: 12.5px; }
/* 结果统计区：五格等宽数字卡片居中换行排列；默认浅灰底，新增记录用浅绿、更新记录用浅蓝、失败记录用浅红、批次号用浅金底分别区分。 */
.result-numbers { position: relative; display: flex; justify-content: center; flex-wrap: wrap; gap: 12px; margin: 24px auto 20px; max-width: 880px; }
.result-numbers > div { flex: 1; min-width: 120px; padding: 15px 12px; border-radius: 16px; background: #f6f4ef; display: flex; flex-direction: column; gap: 5px; }
.result-numbers small { color: #8994a3; font-size: 10.5px; }
.result-numbers strong { font-size: 27px; color: #2a3a50; }
.result-numbers .insert { background: #edf8f4; } .result-numbers .insert strong { color: #17896d; }
.result-numbers .update { background: #eef4fb; } .result-numbers .update strong { color: #3b77b5; }
.result-numbers .failure { background: #fdf0ee; } .result-numbers .failure strong { color: #c4534c; }
.result-numbers .batch { background: #f7f1e6; } .result-numbers .batch strong { color: #916a34; }
/* 失败明细区：浅红底圆角框，标题行带警告图标，下面的列表最多 130px 高并可滚动查看每条错误。 */
.result-errors { max-width: 880px; margin: 0 auto 20px; padding: 13px 16px; text-align: left; border-radius: 13px; color: #9d4b4b; background: #fff6f4; border: 1px solid #f8e0db; font-size: 12px; }
.result-errors strong { display: flex; align-items: center; gap: 5px; margin-bottom: 5px; }
.result-errors ul { margin: 0; padding-left: 19px; max-height: 130px; overflow: auto; line-height: 1.9; }
/* 结果操作按钮组：居中横向排列并允许换行，三个按钮分别用于继续导入、查看销售记录与返回驾驶舱。 */
.result-actions { display: flex; justify-content: center; gap: 10px; flex-wrap: wrap; }
.result-actions .el-icon { margin-right: 4px; }
/* 结果入场过渡：预览卡片与结果卡片出现时，用 0.4s 从下方 18px 淡入到原位，对应模板 transition 的 name="result-slide"。 */
.result-slide-enter-active { transition: all .4s cubic-bezier(.22,1,.36,1); }
.result-slide-enter-from { opacity: 0; transform: translateY(18px); }
/* 响应式断点：≤1000px 上下两区改单列、页头纵向排列；≤680px 步骤条收紧间距并隐藏文字只保留编号，各类卡片减少内边距。 */
@media (max-width: 1000px) { .top-grid { grid-template-columns: 1fr; } .page-head { flex-direction: column; align-items: flex-start; } }
@media (max-width: 680px) { .stepper { padding: 13px 10px; gap: 4px; } .step-item { gap: 6px; } .step-item > div { display: none; } .stepper-line { left: 16%; right: 16%; top: 29px; } .upload-card, .guide-card, .preview-card, .result-card { padding: 20px 16px; } }
</style>
