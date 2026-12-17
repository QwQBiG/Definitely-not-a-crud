<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import BrandMark from '@/components/BrandMark.vue'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const collapsed = ref(false)

const navItems = computed(() => {
  const all = [
    { path: '/dashboard', label: '数据驾驶舱', icon: 'DataAnalysis', hint: 'Overview' },
    { path: '/sales', label: '销售记录', icon: 'Tickets', hint: 'Records' },
    { path: '/brands', label: '品牌与价格', icon: 'PriceTag', hint: 'Brands' },
    { path: '/import', label: '数据导入', icon: 'UploadFilled', hint: 'Import', roles: ['ADMIN'] },
    { path: '/users', label: '用户与权限', icon: 'UserFilled', hint: 'Users', roles: ['ADMIN'] }
  ]
  return all.filter((item) => !item.roles || item.roles.includes(auth.user?.role))
})

const isDark = computed(() => Boolean(route.meta.dark))
const initial = computed(() => (auth.user?.displayName || 'U').slice(0, 1))

const todayText = computed(() => {
  const now = new Date()
  const weekdays = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
  return `${now.getFullYear()}年${now.getMonth() + 1}月${now.getDate()}日 · ${weekdays[now.getDay()]}`
})

async function handleLogout() {
  await auth.logout()
  ElMessage.success('已安全退出')
  router.push('/login')
}
</script>

<template>
  <div class="app-shell" :class="{ collapsed, 'dark-mode': isDark }">
    <aside class="sidebar">
      <div class="side-brand">
        <router-link to="/dashboard" class="brand-link">
          <BrandMark :compact="collapsed" />
        </router-link>
      </div>

      <div v-if="!collapsed" class="nav-caption">工作空间</div>
      <nav class="nav-list">
        <router-link
          v-for="item in navItems"
          :key="item.path"
          :to="item.path"
          class="nav-item"
          :class="{ active: route.path === item.path }"
          :title="collapsed ? item.label : ''"
        >
          <span class="nav-icon"><el-icon :size="19"><component :is="item.icon" /></el-icon></span>
          <span v-if="!collapsed" class="nav-label">{{ item.label }}</span>
          <span v-if="!collapsed" class="nav-hint">{{ item.hint }}</span>
          <span class="nav-glow"></span>
        </router-link>
      </nav>

      <div class="side-spacer"></div>

      <div v-if="!collapsed" class="side-card">
        <div class="side-card-top">
          <span class="live-dot"></span>
          <span>数据服务在线</span>
        </div>
        <p>年度汇总 · 地区 · 季度 · 品牌</p>
        <div class="side-card-line"><i></i></div>
      </div>

      <div class="side-user">
        <div class="avatar">{{ initial }}</div>
        <div v-if="!collapsed" class="user-meta">
          <strong>{{ auth.user?.displayName }}</strong>
          <span>{{ auth.user?.roleLabel }} · {{ auth.user?.username }}</span>
        </div>
        <button v-if="!collapsed" class="logout-btn" title="退出登录" @click="handleLogout">
          <el-icon :size="18"><SwitchButton /></el-icon>
        </button>
      </div>
    </aside>

    <section class="app-stage">
      <header class="topbar">
        <div class="top-left">
          <button class="collapse-btn" :title="collapsed ? '展开侧栏' : '收起侧栏'" @click="collapsed = !collapsed">
            <el-icon :size="19"><component :is="collapsed ? 'Expand' : 'Fold'" /></el-icon>
          </button>
          <div class="crumb">
            <span class="crumb-root">ETHER AUTO</span>
            <span class="crumb-slash">/</span>
            <span class="crumb-current">{{ route.meta.title }}</span>
          </div>
        </div>
        <div class="top-right">
          <div class="date-chip">
            <el-icon><Calendar /></el-icon>
            <span>{{ todayText }}</span>
          </div>
          <div class="role-chip">
            <span class="role-spark"></span>
            {{ auth.user?.roleLabel }}
          </div>
        </div>
      </header>

      <main class="app-main">
        <router-view v-slot="{ Component }">
          <transition name="page" mode="out-in">
            <component :is="Component" :key="route.path" />
          </transition>
        </router-view>
      </main>
    </section>
  </div>
</template>

<style scoped>
.app-shell {
  display: flex;
  min-height: 100vh;
  background:
    radial-gradient(circle at 92% 0%, rgba(232, 192, 120, 0.09), transparent 28%),
    var(--cream);
}

.sidebar {
  position: fixed;
  inset: 0 auto 0 0;
  z-index: 30;
  width: 262px;
  display: flex;
  flex-direction: column;
  padding: 28px 18px 20px;
  color: #eaf0fb;
  background:
    radial-gradient(circle at 16% 0%, rgba(232, 192, 120, 0.14), transparent 26%),
    linear-gradient(180deg, #0a1322 0%, #08101c 62%, #070d17 100%);
  border-right: 1px solid rgba(232, 192, 120, 0.1);
  transition: width 0.28s cubic-bezier(0.4, 0, 0.2, 1);
  overflow: hidden;
}

.sidebar::after {
  content: "";
  position: absolute;
  inset: 0;
  pointer-events: none;
  background-image: radial-gradient(rgba(255, 255, 255, 0.055) 0.7px, transparent 0.7px);
  background-size: 16px 16px;
  mask-image: linear-gradient(to bottom, black, transparent 52%);
}

.collapsed .sidebar {
  width: 86px;
  padding-left: 15px;
  padding-right: 15px;
}

.side-brand {
  position: relative;
  z-index: 1;
  padding: 2px 8px 30px;
  min-height: 78px;
}

.brand-link {
  display: inline-block;
}

.side-brand :deep(.brand-words span) {
  display: none;
}

.side-brand :deep(.brand-words strong) {
  font-size: 23px;
  letter-spacing: 0.16em;
}

.collapsed .side-brand {
  padding-left: 7px;
}

.nav-caption {
  position: relative;
  z-index: 1;
  padding: 0 14px 12px;
  color: rgba(176, 190, 213, 0.5);
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.18em;
}

.nav-list {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.nav-item {
  position: relative;
  display: flex;
  align-items: center;
  gap: 13px;
  min-height: 50px;
  padding: 0 13px;
  border-radius: 14px;
  color: rgba(215, 225, 241, 0.72);
  font-size: 14.5px;
  font-weight: 500;
  overflow: hidden;
  transition: color 0.22s ease, background 0.22s ease, transform 0.22s ease;
}

.nav-item:hover {
  color: #fff;
  background: rgba(255, 255, 255, 0.055);
}

.nav-item.active {
  color: #fff7e6;
  background: linear-gradient(105deg, rgba(232, 192, 120, 0.21), rgba(232, 192, 120, 0.055));
  box-shadow: inset 0 0 0 1px rgba(232, 192, 120, 0.2), 0 10px 24px rgba(0, 0, 0, 0.18);
}

.nav-item.active::before {
  content: "";
  position: absolute;
  left: 0;
  top: 13px;
  bottom: 13px;
  width: 3px;
  border-radius: 0 4px 4px 0;
  background: linear-gradient(#ffe6a9, #c4904b);
  box-shadow: 0 0 12px rgba(232, 192, 120, 0.8);
}

.nav-icon {
  width: 26px;
  height: 26px;
  display: grid;
  place-items: center;
  flex: none;
  color: rgba(232, 192, 120, 0.86);
  transition: transform 0.22s ease;
}

.nav-item:hover .nav-icon {
  transform: scale(1.08);
}

.nav-label {
  white-space: nowrap;
  flex: 1;
}

.nav-hint {
  font-family: var(--font-display);
  font-size: 9.5px;
  letter-spacing: 0.1em;
  text-transform: uppercase;
  color: rgba(197, 207, 224, 0.36);
}

.nav-item.active .nav-hint {
  color: rgba(232, 192, 120, 0.6);
}

.collapsed .nav-item {
  padding: 0;
  justify-content: center;
}

.collapsed .nav-icon {
  width: auto;
}

.side-spacer {
  flex: 1;
}

.side-card {
  position: relative;
  z-index: 1;
  margin: 0 4px 18px;
  padding: 16px 16px 14px;
  border-radius: 16px;
  background: linear-gradient(145deg, rgba(255, 255, 255, 0.075), rgba(255, 255, 255, 0.025));
  border: 1px solid rgba(232, 192, 120, 0.13);
}

.side-card-top {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  font-weight: 600;
  color: #f2e6cd;
}

.live-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: #55d6ad;
  box-shadow: 0 0 0 4px rgba(85, 214, 173, 0.12), 0 0 10px rgba(85, 214, 173, 0.8);
  animation: pulseSoft 2.2s infinite;
}

.side-card p {
  margin: 9px 0 12px;
  color: rgba(202, 213, 230, 0.5);
  font-size: 10.5px;
  letter-spacing: 0.05em;
}

.side-card-line {
  height: 3px;
  border-radius: 99px;
  background: rgba(255, 255, 255, 0.08);
  overflow: hidden;
}

.side-card-line i {
  display: block;
  width: 68%;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #8d5a2c, #f3d58e);
}

.side-user {
  position: relative;
  z-index: 1;
  display: flex;
  align-items: center;
  gap: 11px;
  min-height: 58px;
  padding: 10px 10px;
  border-top: 1px solid rgba(255, 255, 255, 0.075);
}

.avatar {
  width: 38px;
  height: 38px;
  flex: none;
  display: grid;
  place-items: center;
  border-radius: 13px;
  color: #241a0c;
  font-family: var(--font-display);
  font-size: 17px;
  font-weight: 700;
  background: linear-gradient(145deg, #ffe9b4, #c89450);
  box-shadow: 0 8px 18px rgba(0, 0, 0, 0.25);
}

.user-meta {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.user-meta strong {
  font-size: 13px;
  color: #f4f7fc;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.user-meta span {
  font-size: 10.5px;
  color: rgba(193, 204, 222, 0.54);
  white-space: nowrap;
}

.logout-btn {
  width: 32px;
  height: 32px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: 10px;
  color: rgba(209, 219, 235, 0.58);
  background: transparent;
  cursor: pointer;
  transition: all 0.2s ease;
}

.logout-btn:hover {
  color: #ffd9d9;
  background: rgba(214, 91, 91, 0.16);
}

.collapsed .side-user {
  justify-content: center;
  padding-left: 0;
  padding-right: 0;
}

.app-stage {
  flex: 1;
  min-width: 0;
  margin-left: 262px;
  transition: margin-left 0.28s cubic-bezier(0.4, 0, 0.2, 1);
}

.collapsed .app-stage {
  margin-left: 86px;
}

.topbar {
  position: sticky;
  top: 0;
  z-index: 20;
  height: 78px;
  padding: 0 36px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: rgba(243, 241, 236, 0.82);
  backdrop-filter: blur(18px);
  border-bottom: 1px solid rgba(22, 34, 54, 0.07);
  transition: background 0.25s ease, border-color 0.25s ease;
}

.top-left,
.top-right {
  display: flex;
  align-items: center;
}

.top-left {
  gap: 18px;
}

.top-right {
  gap: 12px;
}

.collapse-btn {
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  border: 1px solid rgba(23, 37, 61, 0.1);
  background: rgba(255, 255, 255, 0.55);
  color: #42506a;
  cursor: pointer;
  transition: all 0.2s ease;
}

.collapse-btn:hover {
  color: #0f1a2c;
  border-color: rgba(201, 149, 77, 0.45);
  background: #fff;
}

.crumb {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
}

.crumb-root {
  font-family: var(--font-display);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.16em;
  color: #a37a47;
}

.crumb-slash {
  color: rgba(50, 63, 84, 0.3);
}

.crumb-current {
  font-weight: 650;
  color: #25334a;
}

.date-chip,
.role-chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 36px;
  padding: 0 14px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
  color: #526077;
  background: rgba(255, 255, 255, 0.6);
  border: 1px solid rgba(23, 37, 61, 0.08);
}

.role-chip {
  color: #795526;
  background: rgba(232, 192, 120, 0.16);
  border-color: rgba(201, 149, 77, 0.22);
  font-weight: 650;
}

.role-spark {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #c28b44;
  box-shadow: 0 0 0 3px rgba(201, 149, 77, 0.14);
}

.app-main {
  min-height: calc(100vh - 78px);
  padding: 0 36px 42px;
}

/* Dashboard dark surface */
.dark-mode {
  background:
    radial-gradient(900px 500px at 84% -10%, rgba(75, 102, 166, 0.25), transparent 62%),
    radial-gradient(800px 500px at 12% 18%, rgba(232, 192, 120, 0.09), transparent 62%),
    #070d19;
}

.dark-mode .topbar {
  background: rgba(7, 13, 25, 0.72);
  border-bottom-color: rgba(255, 255, 255, 0.07);
}

.dark-mode .collapse-btn {
  color: #d7c294;
  background: rgba(255, 255, 255, 0.045);
  border-color: rgba(232, 192, 120, 0.16);
}

.dark-mode .collapse-btn:hover {
  background: rgba(255, 255, 255, 0.09);
  color: #fff;
}

.dark-mode .crumb-current {
  color: #edf2fb;
}

.dark-mode .crumb-slash {
  color: rgba(223, 232, 247, 0.28);
}

.dark-mode .date-chip {
  color: rgba(213, 223, 240, 0.68);
  background: rgba(255, 255, 255, 0.045);
  border-color: rgba(255, 255, 255, 0.08);
}

.dark-mode .role-chip {
  color: #f1d493;
  background: rgba(232, 192, 120, 0.1);
  border-color: rgba(232, 192, 120, 0.16);
}

.dark-mode .app-main {
  color: #eef3fb;
}

@media (max-width: 1100px) {
  .topbar {
    padding-left: 24px;
    padding-right: 24px;
  }
  .app-main {
    padding-left: 24px;
    padding-right: 24px;
  }
  .date-chip {
    display: none;
  }
}

@media (max-width: 760px) {
  .sidebar {
    width: 86px;
    padding-left: 15px;
    padding-right: 15px;
  }
  .side-brand {
    padding-left: 7px;
  }
  .brand-words,
  .nav-caption,
  .nav-label,
  .nav-hint,
  .side-card,
  .user-meta,
  .logout-btn {
    display: none;
  }
  .nav-item {
    padding: 0;
    justify-content: center;
  }
  .side-user {
    justify-content: center;
    padding-left: 0;
    padding-right: 0;
  }
  .app-stage,
  .collapsed .app-stage {
    margin-left: 86px;
  }
  .app-main {
    padding-left: 16px;
    padding-right: 16px;
  }
  .topbar {
    padding: 0 16px;
  }
  .role-chip {
    display: none;
  }
}
</style>
