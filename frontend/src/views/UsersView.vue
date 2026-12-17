<script setup>
// 用户与权限页面：路由守卫已限制仅管理员可进入。本页展示账号统计与角色说明，
// 并支持新增账号、编辑资料与角色、启停账号、删除账号。
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { userApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

// 当前登录账号的信息：用于标记“当前账号”徽标，并禁止删除、停用或修改自己的角色。
const auth = useAuthStore()
// 账号列表，由后端返回。每项包含 id、username（登录名）、displayName（显示名）、
// role（ADMIN / SALES）、roleLabel（中文角色名）、enabled（是否允许登录）等字段。
const users = ref([])
// 列表是否正在加载，初始为 true；传给 el-table 的 v-loading 显示加载遮罩。
const loading = ref(true)
// 新增/编辑弹窗是否显示，绑定 el-dialog 的 v-model。
const dialogVisible = ref(false)
// 是否正在提交保存，控制确认按钮 loading 并避免连续点击重复提交。
const saving = ref(false)
// 当前正在编辑的账号对象；null 表示新增模式。
const editing = ref(null)
// el-form 组件实例引用，用来调用 validate() 与 clearValidate()。
const formRef = ref(null)

// 表单数据（响应式对象），新增和编辑共用：
// username 登录名（编辑时只读）；displayName 显示名称；role 角色编码，默认 SALES；
// password 凭据输入值，新增时必填、编辑时留空表示保持不变；enabled 账号是否启用，仅编辑时可切换。
const form = reactive({
  username: '',
  displayName: '',
  role: 'SALES',
  password: '',
  enabled: true
})

// 账号统计，全部由 users 列表实时派生，列表重新加载后自动更新：
// total 账号总数；admins 管理员人数；sales 销售员人数；active 状态为启用的账号数。
const stats = computed(() => ({
  total: users.value.length,
  admins: users.value.filter((u) => u.role === 'ADMIN').length,
  sales: users.value.filter((u) => u.role === 'SALES').length,
  active: users.value.filter((u) => u.enabled).length
}))

// 表单校验规则。写成 computed 是因为规则随 editing 变化：新增和编辑对登录名、凭据的要求不同。
const rules = computed(() => ({
  // 登录名：编辑模式不允许修改，规则为空数组；新增模式必填，并限制为 3～20 位字母、数字或下划线。
  username: editing.value ? [] : [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_]{3,20}$/, message: '3～20 位字母、数字或下划线', trigger: 'blur' }
  ],
  displayName: [{ required: true, message: '请输入显示名称', trigger: 'blur' }],
  role: [{ required: true, message: '请选择角色', trigger: 'change' }],
  // 凭据字段：编辑时使用自定义 validator —— 留空直接 callback() 通过（表示不改），
  // 填了值才检查长度 6～50，不满足时 callback(new Error(...)) 让校验失败；新增时必填且长度 6～50。
  password: editing.value ? [
    { validator: (rule, value, callback) => { if (value && (value.length < 6 || value.length > 50)) callback(new Error('密码长度需为 6～50 位')); else callback() }, trigger: 'blur' }
  ] : [
    { required: true, message: '请设置初始密码', trigger: 'blur' },
    { min: 6, max: 50, message: '密码长度需为 6～50 位', trigger: 'blur' }
  ]
}))

// 加载账号列表：无入参、无返回值，更新 users 与 loading。
// 成功时把后端返回的数组赋给 users；失败时弹出错误消息，finally 中无论结果如何都关闭加载态。
async function load() {
  loading.value = true
  try {
    users.value = await userApi.list()
  } catch (error) {
    ElMessage.error(error.message || '用户列表加载失败')
  } finally {
    loading.value = false
  }
}

// 打开“新增用户”弹窗：editing 置空表示新增，把表单恢复为默认值
// （登录名、显示名、凭据清空，角色为销售员，状态为启用），显示弹窗并清除上次的校验提示。
function openCreate() {
  editing.value = null
  form.username = ''
  form.displayName = ''
  form.role = 'SALES'
  form.password = ''
  form.enabled = true
  dialogVisible.value = true
  formRef.value?.clearValidate()
}

// 打开“编辑用户”弹窗：入参 user 是被点击的账号行。
// 记录该账号引用供保存时取 id，把登录名、显示名、角色、启用状态复制进表单；
// 凭据字段刻意留空——页面拿不到原凭据，留空提交即保持原有凭据不变。最后显示弹窗并清掉旧校验状态。
function openEdit(user) {
  editing.value = user
  form.username = user.username
  form.displayName = user.displayName
  form.role = user.role
  form.password = ''
  form.enabled = user.enabled
  dialogVisible.value = true
  formRef.value?.clearValidate()
}

// 保存表单：先触发校验，未通过则 validate() reject，catch 后直接返回；
// 通过后根据 editing 判断走更新还是新增，成功则关闭弹窗并重新加载列表。
async function save() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  saving.value = true
  try {
    if (editing.value) {
      // 编辑：只提交可修改的字段，登录名不参与更新；去掉显示名首尾空格。
      const payload = { displayName: form.displayName.trim(), role: form.role, enabled: form.enabled }
      // 只有用户填写了新的凭据才把它加入请求体；留空则不带该字段，后端保持原值。
      if (form.password) payload.password = form.password
      await userApi.update(editing.value.id, payload)
      ElMessage.success('用户信息已更新')
    } else {
      // 新增：提交完整资料，登录名与显示名去空格，状态由后端默认启用。
      await userApi.create({ username: form.username.trim(), displayName: form.displayName.trim(), role: form.role, password: form.password })
      ElMessage.success('新用户已创建')
    }
    dialogVisible.value = false
    await load()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

// 删除账号：入参 user 是表格行数据。先弹确认框，提示删除后立即无法登录；
// 用户取消时 confirm 会 reject，catch 后直接返回，不发送删除请求。
async function remove(user) {
  try {
    await ElMessageBox.confirm(`确定删除账号“${user.displayName}（${user.username}）”吗？删除后该账号将立即无法登录。`, '删除用户', {
      confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning'
    })
  } catch {
    return
  }
  // 确认后调用删除接口，成功后提示并刷新列表；后端若拒绝（如受保护账号）则在 catch 中显示原因。
  try {
    await userApi.remove(user.id)
    ElMessage.success('用户已删除')
    await load()
  } catch (error) {
    ElMessage.error(error.message || '删除失败')
  }
}

// 组件挂载后自动加载账号列表。
onMounted(load)
</script>

<template>
  <!-- 页面根容器：沿用全局 .page 的顶部留白，并加上 users-page 作为本页标记类。 -->
  <div class="page users-page">
    <!-- 页头：左侧英文眉题、标题和职责说明；右侧“新增用户”按钮点击后打开新增弹窗。 -->
    <header class="page-head">
      <div>
        <div class="eyebrow"><span></span>ACCESS CONTROL</div>
        <h1>用户与权限</h1>
        <p>管理可登录系统的账号、角色与启用状态。不同角色拥有不同的菜单与操作权限。</p>
      </div>
      <el-button type="primary" size="large" @click="openCreate"><el-icon><Plus /></el-icon><span>新增用户</span></el-button>
    </header>

    <!-- 账号概览：四张统计卡片分别读取 stats 的 total、admins、sales、active，数字随列表自动更新。 -->
    <section class="stat-row">
      <div class="stat-card"><span class="stat-icon all"><el-icon :size="21"><UserFilled /></el-icon></span><div><small>账号总数</small><strong class="font-display">{{ stats.total }}</strong></div></div>
      <div class="stat-card"><span class="stat-icon admin"><el-icon :size="21"><Monitor /></el-icon></span><div><small>管理员</small><strong class="font-display">{{ stats.admins }}</strong></div></div>
      <div class="stat-card"><span class="stat-icon sales"><el-icon :size="21"><Sell /></el-icon></span><div><small>销售员</small><strong class="font-display">{{ stats.sales }}</strong></div></div>
      <div class="stat-card"><span class="stat-icon active"><el-icon :size="21"><CircleCheckFilled /></el-icon></span><div><small>可用账号</small><strong class="font-display">{{ stats.active }}</strong></div></div>
    </section>

    <!-- 角色权限说明：两张静态对比卡片，逐项列出管理员与销售员各自能做什么、不能做什么。
         带 disabled 类的项显示为灰色叉号，表示该角色没有对应权限。 -->
    <section class="roles-intro">
      <div class="role-card admin-role">
        <div class="role-head"><span class="role-art"><el-icon :size="21"><Monitor /></el-icon></span><div><strong>管理员</strong><small>ADMIN · 全局管理权限</small></div></div>
        <div class="role-perms"><span><el-icon><Select /></el-icon>数据驾驶舱与统计</span><span><el-icon><Select /></el-icon>销售记录查询、新增、修改、删除</span><span><el-icon><Select /></el-icon>品牌新增、改价、删除</span><span><el-icon><Select /></el-icon>Excel 导入与导出</span><span><el-icon><Select /></el-icon>用户与权限管理</span></div>
      </div>
      <div class="role-card sales-role">
        <div class="role-head"><span class="role-art"><el-icon :size="21"><Sell /></el-icon></span><div><strong>销售员</strong><small>SALES · 日常业务权限</small></div></div>
        <div class="role-perms"><span><el-icon><Select /></el-icon>数据驾驶舱与统计</span><span><el-icon><Select /></el-icon>销售记录查询、新增、修改</span><span><el-icon><Select /></el-icon>查看品牌与价格</span><span class="disabled"><el-icon><Close /></el-icon>不能删除记录、管理品牌与导入</span><span class="disabled"><el-icon><Close /></el-icon>不能进入用户管理</span></div>
      </div>
    </section>

    <!-- 账号表格卡片：头部是标题、安全说明与账号数量胶囊；下方表格在加载时显示遮罩，数据来自 users。 -->
    <section class="table-card">
      <div class="table-head">
        <div><strong>系统账号</strong><small>密码采用 BCrypt 加密保存，页面与接口永远不会返回密码密文</small></div>
        <span class="count-pill">{{ users.length }} 个账号</span>
      </div>
      <el-table v-loading="loading" :data="users" style="width: 100%">
        <!-- 用户列：首字头像 + 显示名 + @登录名；当前登录账号在名字后追加“当前账号”标记。 -->
        <el-table-column label="用户" min-width="230">
          <template #default="{ row }">
            <div class="user-cell">
              <span class="user-avatar" :class="row.role === 'ADMIN' ? 'admin' : 'sales'">{{ row.displayName.slice(0, 1) }}</span>
              <div><strong>{{ row.displayName }}<em v-if="row.id === auth.user?.id">当前账号</em></strong><small>@{{ row.username }}</small></div>
            </div>
          </template>
        </el-table-column>
        <!-- 角色列：按 role 选择管理员/销售员图标与配色，文字显示后端给出的 roleLabel。 -->
        <el-table-column label="角色" width="170">
          <template #default="{ row }"><span class="role-tag" :class="row.role === 'ADMIN' ? 'admin' : 'sales'"><el-icon><component :is="row.role === 'ADMIN' ? 'Monitor' : 'Sell'" /></el-icon>{{ row.roleLabel }}</span></template>
        </el-table-column>
        <!-- 状态列：enabled 为真显示绿色“已启用”，为假时追加 off 类显示红色“已停用”。 -->
        <el-table-column label="状态" width="130">
          <template #default="{ row }"><span class="status-dot" :class="{ off: !row.enabled }"><i></i>{{ row.enabled ? '已启用' : '已停用' }}</span></template>
        </el-table-column>
        <!-- 权限范围列：按角色显示一句权限概述，仅作说明，实际权限由前后端校验。 -->
        <el-table-column label="权限范围" min-width="260">
          <template #default="{ row }"><span class="scope-text">{{ row.role === 'ADMIN' ? '全系统管理 · 数据导入 · 用户管理' : '销售业务操作 · 数据只读分析' }}</span></template>
        </el-table-column>
        <!-- 操作列：编辑调用 openEdit(row)；删除按钮在当前登录账号自己那一行禁用，
             并用 :title 给出禁用原因，避免误删当前会话账号导致管理入口丢失。 -->
        <el-table-column label="操作" width="170" align="right">
          <template #default="{ row }">
            <button class="row-action edit" @click="openEdit(row)"><el-icon><EditPen /></el-icon><span>编辑</span></button>
            <button class="row-action delete" :disabled="row.id === auth.user?.id" :title="row.id === auth.user?.id ? '不能删除当前登录账号' : '删除用户'" @click="remove(row)"><el-icon><Delete /></el-icon></button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <!-- 新增/编辑弹窗：标题由 editing 决定；禁止点击遮罩关闭，关闭时销毁内容重置表单。 -->
    <el-dialog v-model="dialogVisible" :title="editing ? '编辑用户' : '新增用户'" width="540px" :close-on-click-modal="false" destroy-on-close>
      <!-- 表单：ref 供校验，:model 与 :rules 绑定数据与规则，submit.prevent 统一交给 save。 -->
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="save">
        <div class="form-row">
          <!-- 登录名：编辑模式通过 :disabled="!!editing" 置灰，因为登录名创建后不允许修改；新增时可输入 3～20 位。 -->
          <el-form-item label="登录名" prop="username" class="grow">
            <el-input v-model="form.username" :disabled="!!editing" placeholder="3～20 位字母、数字或下划线" maxlength="20" size="large" />
          </el-form-item>
          <!-- 显示名称：用于界面展示的姓名或昵称，最长 30 个字符。 -->
          <el-form-item label="显示名称" prop="displayName" class="grow">
            <el-input v-model="form.displayName" placeholder="例如：销售专员" maxlength="30" size="large" />
          </el-form-item>
        </div>
        <el-form-item label="角色" prop="role">
          <!-- 角色选择：两个普通按钮组成自绘单选组，点击写入 form.role；active 类表示当前选中。
               正在编辑自己时两个按钮都禁用，防止管理员把自己降级后失去管理入口。 -->
          <div class="role-picker">
            <button type="button" :class="{ active: form.role === 'ADMIN' }" :disabled="editing && editing.id === auth.user?.id" @click="form.role = 'ADMIN'">
              <span class="pick-icon admin"><el-icon><Monitor /></el-icon></span>
              <span><strong>管理员</strong><small>全局管理、导入数据、维护用户</small></span>
            </button>
            <button type="button" :class="{ active: form.role === 'SALES' }" :disabled="editing && editing.id === auth.user?.id" @click="form.role = 'SALES'">
              <span class="pick-icon sales"><el-icon><Sell /></el-icon></span>
              <span><strong>销售员</strong><small>销售记录新增、修改与数据查看</small></span>
            </button>
          </div>
        </el-form-item>
        <!-- 凭据输入框：新增时必填，编辑时留空表示保持原值；type="password" 默认掩码，show-password 显示眼睛图标切换明文。 -->
        <el-form-item :label="editing ? '重置密码（可选）' : '初始密码'" prop="password">
          <el-input v-model="form.password" type="password" show-password :placeholder="editing ? '留空表示保持原密码不变' : '6～50 位，请使用安全密码'" maxlength="50" size="large" autocomplete="new-password" />
        </el-form-item>
        <!-- 账号状态：只在编辑时出现；el-switch 双向绑定 form.enabled。
             编辑当前登录账号时开关被禁用并显示说明，防止把自己的账号停用后无法继续操作。 -->
        <el-form-item v-if="editing" label="账号状态">
          <div class="switch-line">
            <el-switch v-model="form.enabled" :disabled="editing.id === auth.user?.id" />
            <span>{{ form.enabled ? '允许登录系统' : '禁止登录系统' }}</span>
            <small v-if="editing.id === auth.user?.id">不能停用当前登录的账号</small>
          </div>
        </el-form-item>
      </el-form>
      <!-- 底部按钮：取消直接关闭；确认按钮 loading 跟随 saving，并按新增/编辑显示不同文字。 -->
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">{{ editing ? '保存修改' : '创建用户' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
/* 页面与页头：顶部留白 34px；页头左右两端分布、底边对齐，左侧标题区与右侧新增按钮之间保持 24px 间距。 */
.page { padding-top: 34px; }
.page-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 24px; margin-bottom: 24px; }
/* 页头文字层级：金色英文眉题配渐隐短线，主标题使用展示字体与 clamp 自适应字号，说明文字为灰蓝色小字。 */
.eyebrow { display: flex; align-items: center; gap: 8px; color: #a4763d; font-family: var(--font-display); font-size: 10px; font-weight: 700; letter-spacing: .21em; }
.eyebrow span { width: 22px; height: 1px; background: linear-gradient(90deg, #b7874d, transparent); }
.page-head h1 { margin: 11px 0 8px; font-family: var(--font-display); font-size: clamp(30px, 3vw, 40px); font-weight: 700; color: #152238; letter-spacing: .02em; }
.page-head p { margin: 0; color: #7b8492; font-size: 13.5px; }
.page-head .el-icon { margin-right: 5px; }
/* 账号统计区：四列等宽网格，每张卡片是纸白底圆角块，左侧放彩色图标，右侧上下排列指标名与大号数字。 */
.stat-row { display: grid; grid-template-columns: repeat(4, 1fr); gap: 15px; margin-bottom: 18px; }
.stat-card { display: flex; align-items: center; gap: 13px; padding: 17px 19px; border-radius: 19px; background: var(--paper); border: 1px solid rgba(24,38,60,.07); box-shadow: 0 12px 30px rgba(21,34,54,.045); }
/* 四类统计图标配色：蓝灰表示账号总数，暖金表示管理员，青蓝表示销售员，翠绿表示可用账号。 */
.stat-icon { width: 42px; height: 42px; display: grid; place-items: center; border-radius: 13px; }
.stat-icon.all { color: #5c6f8c; background: #eef2f7; }
.stat-icon.admin { color: #9b6e31; background: #f8edd9; }
.stat-icon.sales { color: #297a7e; background: #e4f4f2; }
.stat-icon.active { color: #21866c; background: #e5f5ee; }
.stat-card div { display: flex; flex-direction: column; gap: 1px; }
.stat-card small { font-size: 10.5px; color: #8a94a3; }
.stat-card strong { font-size: 26px; color: #1d2c43; line-height: 1.15; }
/* 角色说明区：两列等宽的对比卡片，管理员卡使用暖金渐变底，销售员卡使用青绿渐变底，以色调区分两类角色。 */
.roles-intro { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; margin-bottom: 18px; }
/* 单张角色卡：21px 圆角、细边框和浅投影；头部是图标与角色名称，下面列出权限清单。 */
.role-card { padding: 20px 22px; border-radius: 21px; border: 1px solid rgba(24,38,60,.07); box-shadow: 0 12px 30px rgba(21,34,54,.04); }
.admin-role { background: linear-gradient(145deg, #fffdf8, #faf3e7); }
.sales-role { background: linear-gradient(145deg, #fbfefd, #eef8f6); }
.role-head { display: flex; align-items: center; gap: 11px; margin-bottom: 14px; }
.role-art { width: 40px; height: 40px; display: grid; place-items: center; border-radius: 12px; }
.admin-role .role-art { color: #986b30; background: #f4e5c9; }
.sales-role .role-art { color: #287a7d; background: #d9f0ed; }
.role-head div { display: flex; flex-direction: column; gap: 2px; }
.role-head strong { font-size: 15px; color: #21324a; }
.role-head small { font-family: var(--font-display); font-size: 9px; letter-spacing: .1em; color: #8e98a7; }
/* 权限清单：两列网格排列，每项前有小图标；带 disabled 类的条目变灰并改用叉号，表示该角色不具备的权限。 */
.role-perms { display: grid; grid-template-columns: 1fr 1fr; gap: 7px 12px; }
.role-perms span { display: flex; align-items: center; gap: 5px; font-size: 11.5px; color: #4e5f75; }
.role-perms span .el-icon { color: #b1844c; font-size: 13px; flex: none; }
.sales-role .role-perms span .el-icon { color: #30918f; }
.role-perms span.disabled { color: #9aa3ad; }
.role-perms span.disabled .el-icon { color: #c8ced5; }
/* 账号表格卡片：纸白底大圆角，带细边框与投影；头部左侧是标题与说明、右侧是账号数量胶囊，下方是 Element Plus 表格。 */
.table-card { padding: 20px 22px 14px; border-radius: 22px; background: var(--paper); border: 1px solid rgba(24,38,60,.07); box-shadow: 0 16px 42px rgba(21,34,54,.055); }
.table-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 2px 4px 16px; }
.table-head > div { display: flex; align-items: baseline; gap: 10px; flex-wrap: wrap; }
.table-head strong { font-size: 15px; color: #1c2a40; }
.table-head small { color: #9098a5; font-size: 11px; }
.count-pill { padding: 5px 11px; border-radius: 99px; font-size: 10.5px; color: #866638; background: #f7f0e4; white-space: nowrap; }
/* 用户列：首字头像按角色使用金色或青绿渐变底；显示名为深色粗体，当前登录账号旁带暖色小徽标，第二行是等宽字体的登录名。 */
.user-cell { display: flex; align-items: center; gap: 11px; }
.user-avatar { width: 38px; height: 38px; flex: none; display: grid; place-items: center; border-radius: 12px; color: #fff; font-family: var(--font-display); font-size: 15px; font-weight: 700; }
.user-avatar.admin { background: linear-gradient(145deg, #d8ad6b, #a67338); }
.user-avatar.sales { background: linear-gradient(145deg, #56b9b5, #2b8589); }
.user-cell > div { display: flex; flex-direction: column; gap: 3px; }
.user-cell strong { display: flex; align-items: center; gap: 7px; font-size: 13.5px; color: #23334a; }
.user-cell strong em { font-style: normal; font-size: 9px; font-weight: 500; color: #9a6d36; padding: 2px 6px; border-radius: 99px; background: #f8eedc; }
.user-cell small { font-family: Consolas, monospace; color: #929ba8; font-size: 11px; }
/* 角色胶囊与账号状态：管理员为金棕色系、销售员为青绿色系；状态点默认绿色表示启用，追加 off 类后变为红色表示停用。 */
.role-tag { display: inline-flex; align-items: center; gap: 5px; padding: 5px 10px; border-radius: 99px; font-size: 11px; font-weight: 600; }
.role-tag.admin { color: #8e6128; background: #f9eedb; }
.role-tag.sales { color: #26797c; background: #e5f4f2; }
.status-dot { display: inline-flex; align-items: center; gap: 6px; font-size: 11.5px; font-weight: 500; color: #238066; }
.status-dot i { width: 6px; height: 6px; border-radius: 50%; background: #35b58f; box-shadow: 0 0 0 3px rgba(53,181,143,.13); }
.status-dot.off { color: #9a6060; }
.status-dot.off i { background: #cf7070; box-shadow: 0 0 0 3px rgba(207,112,112,.13); }
/* 权限范围说明使用蓝灰色小字；下方是行内编辑、删除按钮的样式声明。 */
.scope-text { font-size: 11.5px; color: #657388; }
/* 行内操作按钮：透明底、圆角，只有悬停时才出现浅蓝（编辑）或浅红（删除）底色；删除按钮在禁用状态下降低透明度并显示禁止光标。 */
.row-action { display: inline-flex; align-items: center; justify-content: center; gap: 4px; height: 30px; border-radius: 9px; border: 1px solid transparent; background: transparent; cursor: pointer; vertical-align: middle; transition: all .18s ease; }
.row-action.edit { padding: 0 10px; margin-right: 3px; color: #476281; font-size: 11.5px; font-weight: 600; }
.row-action.edit:hover { background: #edf3fa; border-color: #dbe7f3; color: #1b3e69; }
.row-action.delete { width: 30px; color: #b96161; }
.row-action.delete:hover:not(:disabled) { background: #fcecec; border-color: #f6dada; color: #b33c3c; }
.row-action.delete:disabled { opacity: .32; cursor: not-allowed; }
/* 弹窗表单：登录名与显示名称同一行等宽排列，.grow 让两者均分空间；窄屏时改为纵向堆叠。 */
.form-row { display: flex; gap: 14px; }
.form-row .grow { flex: 1; min-width: 0; }
/* 角色选择：两列按钮卡片，左侧图标、右侧两行文字；选中项使用金色边框与暖色底，禁用项（编辑自己时）半透明且不可点击。 */
.role-picker { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; width: 100%; }
.role-picker button { display: flex; align-items: center; gap: 10px; padding: 12px 12px; border-radius: 14px; background: #faf9f6; border: 1.5px solid #ebe7df; text-align: left; cursor: pointer; transition: all .2s ease; }
.role-picker button:hover:not(:disabled) { border-color: #c7a56e; }
.role-picker button.active { border-color: #b7874d; background: #fcf6eb; box-shadow: 0 6px 15px rgba(183,135,77,.11); }
.role-picker button:disabled { cursor: not-allowed; opacity: .72; }
.pick-icon { width: 34px; height: 34px; flex: none; display: grid; place-items: center; border-radius: 10px; }
.pick-icon.admin { color: #996b2f; background: #f5e6c9; }
.pick-icon.sales { color: #287a7d; background: #dcf1ef; }
.role-picker button > span:last-child { display: flex; flex-direction: column; gap: 2px; }
.role-picker strong { font-size: 12.5px; color: #25354b; }
.role-picker small { font-size: 9.5px; color: #8d97a5; line-height: 1.4; }
/* 账号状态开关行：开关、状态说明与补充小字横向排列，用于表达当前账号启用或停用，以及不能停用自己的限制。 */
.switch-line { display: flex; align-items: center; gap: 9px; font-size: 12.5px; color: #43536a; }
.switch-line small { color: #9a8d79; font-size: 10.5px; margin-left: 4px; }
/* 响应式断点：≤1050px 统计卡片改两列、角色说明改单列；≤760px 页头纵向排列，权限清单与角色选择改单列，表单行纵向，表格卡片收紧内边距。 */
@media (max-width: 1050px) { .stat-row { grid-template-columns: repeat(2, 1fr); } .roles-intro { grid-template-columns: 1fr; } }
@media (max-width: 760px) { .page-head { flex-direction: column; align-items: flex-start; } .role-perms { grid-template-columns: 1fr; } .form-row { flex-direction: column; gap: 0; } .role-picker { grid-template-columns: 1fr; } .table-card { padding: 16px 12px 10px; } }
</style>
