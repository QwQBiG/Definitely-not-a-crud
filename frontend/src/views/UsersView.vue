<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { userApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const users = ref([])
const loading = ref(true)
const dialogVisible = ref(false)
const saving = ref(false)
const editing = ref(null)
const formRef = ref(null)

const form = reactive({
  username: '',
  displayName: '',
  role: 'SALES',
  password: '',
  enabled: true
})

const stats = computed(() => ({
  total: users.value.length,
  admins: users.value.filter((u) => u.role === 'ADMIN').length,
  sales: users.value.filter((u) => u.role === 'SALES').length,
  active: users.value.filter((u) => u.enabled).length
}))

const rules = computed(() => ({
  username: editing.value ? [] : [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { pattern: /^[A-Za-z0-9_]{3,20}$/, message: '3～20 位字母、数字或下划线', trigger: 'blur' }
  ],
  displayName: [{ required: true, message: '请输入显示名称', trigger: 'blur' }],
  role: [{ required: true, message: '请选择角色', trigger: 'change' }],
  password: editing.value ? [
    { validator: (rule, value, callback) => { if (value && (value.length < 6 || value.length > 50)) callback(new Error('密码长度需为 6～50 位')); else callback() }, trigger: 'blur' }
  ] : [
    { required: true, message: '请设置初始密码', trigger: 'blur' },
    { min: 6, max: 50, message: '密码长度需为 6～50 位', trigger: 'blur' }
  ]
}))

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
      const payload = { displayName: form.displayName.trim(), role: form.role, enabled: form.enabled }
      if (form.password) payload.password = form.password
      await userApi.update(editing.value.id, payload)
      ElMessage.success('用户信息已更新')
    } else {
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

async function remove(user) {
  try {
    await ElMessageBox.confirm(`确定删除账号“${user.displayName}（${user.username}）”吗？删除后该账号将立即无法登录。`, '删除用户', {
      confirmButtonText: '确认删除', cancelButtonText: '取消', type: 'warning'
    })
  } catch {
    return
  }
  try {
    await userApi.remove(user.id)
    ElMessage.success('用户已删除')
    await load()
  } catch (error) {
    ElMessage.error(error.message || '删除失败')
  }
}

onMounted(load)
</script>

<template>
  <div class="page users-page">
    <header class="page-head">
      <div>
        <div class="eyebrow"><span></span>ACCESS CONTROL</div>
        <h1>用户与权限</h1>
        <p>管理可登录系统的账号、角色与启用状态。不同角色拥有不同的菜单与操作权限。</p>
      </div>
      <el-button type="primary" size="large" @click="openCreate"><el-icon><Plus /></el-icon><span>新增用户</span></el-button>
    </header>

    <section class="stat-row">
      <div class="stat-card"><span class="stat-icon all"><el-icon :size="21"><UserFilled /></el-icon></span><div><small>账号总数</small><strong class="font-display">{{ stats.total }}</strong></div></div>
      <div class="stat-card"><span class="stat-icon admin"><el-icon :size="21"><Monitor /></el-icon></span><div><small>管理员</small><strong class="font-display">{{ stats.admins }}</strong></div></div>
      <div class="stat-card"><span class="stat-icon sales"><el-icon :size="21"><Sell /></el-icon></span><div><small>销售员</small><strong class="font-display">{{ stats.sales }}</strong></div></div>
      <div class="stat-card"><span class="stat-icon active"><el-icon :size="21"><CircleCheckFilled /></el-icon></span><div><small>可用账号</small><strong class="font-display">{{ stats.active }}</strong></div></div>
    </section>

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

    <section class="table-card">
      <div class="table-head">
        <div><strong>系统账号</strong><small>密码采用 BCrypt 加密保存，页面与接口永远不会返回密码密文</small></div>
        <span class="count-pill">{{ users.length }} 个账号</span>
      </div>
      <el-table v-loading="loading" :data="users" style="width: 100%">
        <el-table-column label="用户" min-width="230">
          <template #default="{ row }">
            <div class="user-cell">
              <span class="user-avatar" :class="row.role === 'ADMIN' ? 'admin' : 'sales'">{{ row.displayName.slice(0, 1) }}</span>
              <div><strong>{{ row.displayName }}<em v-if="row.id === auth.user?.id">当前账号</em></strong><small>@{{ row.username }}</small></div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="角色" width="170">
          <template #default="{ row }"><span class="role-tag" :class="row.role === 'ADMIN' ? 'admin' : 'sales'"><el-icon><component :is="row.role === 'ADMIN' ? 'Monitor' : 'Sell'" /></el-icon>{{ row.roleLabel }}</span></template>
        </el-table-column>
        <el-table-column label="状态" width="130">
          <template #default="{ row }"><span class="status-dot" :class="{ off: !row.enabled }"><i></i>{{ row.enabled ? '已启用' : '已停用' }}</span></template>
        </el-table-column>
        <el-table-column label="权限范围" min-width="260">
          <template #default="{ row }"><span class="scope-text">{{ row.role === 'ADMIN' ? '全系统管理 · 数据导入 · 用户管理' : '销售业务操作 · 数据只读分析' }}</span></template>
        </el-table-column>
        <el-table-column label="操作" width="170" align="right">
          <template #default="{ row }">
            <button class="row-action edit" @click="openEdit(row)"><el-icon><EditPen /></el-icon><span>编辑</span></button>
            <button class="row-action delete" :disabled="row.id === auth.user?.id" :title="row.id === auth.user?.id ? '不能删除当前登录账号' : '删除用户'" @click="remove(row)"><el-icon><Delete /></el-icon></button>
          </template>
        </el-table-column>
      </el-table>
    </section>

    <el-dialog v-model="dialogVisible" :title="editing ? '编辑用户' : '新增用户'" width="540px" :close-on-click-modal="false" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent="save">
        <div class="form-row">
          <el-form-item label="登录名" prop="username" class="grow">
            <el-input v-model="form.username" :disabled="!!editing" placeholder="3～20 位字母、数字或下划线" maxlength="20" size="large" />
          </el-form-item>
          <el-form-item label="显示名称" prop="displayName" class="grow">
            <el-input v-model="form.displayName" placeholder="例如：销售专员" maxlength="30" size="large" />
          </el-form-item>
        </div>
        <el-form-item label="角色" prop="role">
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
        <el-form-item :label="editing ? '重置密码（可选）' : '初始密码'" prop="password">
          <el-input v-model="form.password" type="password" show-password :placeholder="editing ? '留空表示保持原密码不变' : '6～50 位，请使用安全密码'" maxlength="50" size="large" autocomplete="new-password" />
        </el-form-item>
        <el-form-item v-if="editing" label="账号状态">
          <div class="switch-line">
            <el-switch v-model="form.enabled" :disabled="editing.id === auth.user?.id" />
            <span>{{ form.enabled ? '允许登录系统' : '禁止登录系统' }}</span>
            <small v-if="editing.id === auth.user?.id">不能停用当前登录的账号</small>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">{{ editing ? '保存修改' : '创建用户' }}</el-button>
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
.page-head .el-icon { margin-right: 5px; }
.stat-row { display: grid; grid-template-columns: repeat(4, 1fr); gap: 15px; margin-bottom: 18px; }
.stat-card { display: flex; align-items: center; gap: 13px; padding: 17px 19px; border-radius: 19px; background: var(--paper); border: 1px solid rgba(24,38,60,.07); box-shadow: 0 12px 30px rgba(21,34,54,.045); }
.stat-icon { width: 42px; height: 42px; display: grid; place-items: center; border-radius: 13px; }
.stat-icon.all { color: #5c6f8c; background: #eef2f7; }
.stat-icon.admin { color: #9b6e31; background: #f8edd9; }
.stat-icon.sales { color: #297a7e; background: #e4f4f2; }
.stat-icon.active { color: #21866c; background: #e5f5ee; }
.stat-card div { display: flex; flex-direction: column; gap: 1px; }
.stat-card small { font-size: 10.5px; color: #8a94a3; }
.stat-card strong { font-size: 26px; color: #1d2c43; line-height: 1.15; }
.roles-intro { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; margin-bottom: 18px; }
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
.role-perms { display: grid; grid-template-columns: 1fr 1fr; gap: 7px 12px; }
.role-perms span { display: flex; align-items: center; gap: 5px; font-size: 11.5px; color: #4e5f75; }
.role-perms span .el-icon { color: #b1844c; font-size: 13px; flex: none; }
.sales-role .role-perms span .el-icon { color: #30918f; }
.role-perms span.disabled { color: #9aa3ad; }
.role-perms span.disabled .el-icon { color: #c8ced5; }
.table-card { padding: 20px 22px 14px; border-radius: 22px; background: var(--paper); border: 1px solid rgba(24,38,60,.07); box-shadow: 0 16px 42px rgba(21,34,54,.055); }
.table-head { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 2px 4px 16px; }
.table-head > div { display: flex; align-items: baseline; gap: 10px; flex-wrap: wrap; }
.table-head strong { font-size: 15px; color: #1c2a40; }
.table-head small { color: #9098a5; font-size: 11px; }
.count-pill { padding: 5px 11px; border-radius: 99px; font-size: 10.5px; color: #866638; background: #f7f0e4; white-space: nowrap; }
.user-cell { display: flex; align-items: center; gap: 11px; }
.user-avatar { width: 38px; height: 38px; flex: none; display: grid; place-items: center; border-radius: 12px; color: #fff; font-family: var(--font-display); font-size: 15px; font-weight: 700; }
.user-avatar.admin { background: linear-gradient(145deg, #d8ad6b, #a67338); }
.user-avatar.sales { background: linear-gradient(145deg, #56b9b5, #2b8589); }
.user-cell > div { display: flex; flex-direction: column; gap: 3px; }
.user-cell strong { display: flex; align-items: center; gap: 7px; font-size: 13.5px; color: #23334a; }
.user-cell strong em { font-style: normal; font-size: 9px; font-weight: 500; color: #9a6d36; padding: 2px 6px; border-radius: 99px; background: #f8eedc; }
.user-cell small { font-family: Consolas, monospace; color: #929ba8; font-size: 11px; }
.role-tag { display: inline-flex; align-items: center; gap: 5px; padding: 5px 10px; border-radius: 99px; font-size: 11px; font-weight: 600; }
.role-tag.admin { color: #8e6128; background: #f9eedb; }
.role-tag.sales { color: #26797c; background: #e5f4f2; }
.status-dot { display: inline-flex; align-items: center; gap: 6px; font-size: 11.5px; font-weight: 500; color: #238066; }
.status-dot i { width: 6px; height: 6px; border-radius: 50%; background: #35b58f; box-shadow: 0 0 0 3px rgba(53,181,143,.13); }
.status-dot.off { color: #9a6060; }
.status-dot.off i { background: #cf7070; box-shadow: 0 0 0 3px rgba(207,112,112,.13); }
.scope-text { font-size: 11.5px; color: #657388; }
.row-action { display: inline-flex; align-items: center; justify-content: center; gap: 4px; height: 30px; border-radius: 9px; border: 1px solid transparent; background: transparent; cursor: pointer; vertical-align: middle; transition: all .18s ease; }
.row-action.edit { padding: 0 10px; margin-right: 3px; color: #476281; font-size: 11.5px; font-weight: 600; }
.row-action.edit:hover { background: #edf3fa; border-color: #dbe7f3; color: #1b3e69; }
.row-action.delete { width: 30px; color: #b96161; }
.row-action.delete:hover:not(:disabled) { background: #fcecec; border-color: #f6dada; color: #b33c3c; }
.row-action.delete:disabled { opacity: .32; cursor: not-allowed; }
.form-row { display: flex; gap: 14px; }
.form-row .grow { flex: 1; min-width: 0; }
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
.switch-line { display: flex; align-items: center; gap: 9px; font-size: 12.5px; color: #43536a; }
.switch-line small { color: #9a8d79; font-size: 10.5px; margin-left: 4px; }
@media (max-width: 1050px) { .stat-row { grid-template-columns: repeat(2, 1fr); } .roles-intro { grid-template-columns: 1fr; } }
@media (max-width: 760px) { .page-head { flex-direction: column; align-items: flex-start; } .role-perms { grid-template-columns: 1fr; } .form-row { flex-direction: column; gap: 0; } .role-picker { grid-template-columns: 1fr; } .table-card { padding: 16px 12px 10px; } }
</style>
