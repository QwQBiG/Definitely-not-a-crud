<script setup>
// 后台主布局：左侧是可折叠导航栏，右侧是顶部栏和 <router-view> 页面出口。
// 登录后的所有业务页面都作为本布局的子路由渲染，因此只需在这里维护一套导航、用户信息与退出逻辑。
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import BrandMark from '@/components/BrandMark.vue'
import { useAuthStore } from '@/stores/auth'

// route 是当前路由信息（当前地址 path、路由 meta 等）；router 用于编程式跳转；auth 是登录状态仓库。
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
// 侧栏是否收起：false 为展开（显示图标与文字，宽 262px），true 为收起（只显示图标，宽 86px）。
const collapsed = ref(false)

// 当前用户可见的导航菜单列表。计算属性依赖 auth.user，登录用户或角色变化时会自动重新过滤。
const navItems = computed(() => {
  // 全量菜单配置：path 为跳转地址，label 为中文名称，icon 为全局注册的 Element Plus 图标名，
  // hint 为右侧英文小字，roles 为可选的允许角色列表（不写表示所有已登录用户都能看到）。
  const all = [
    { path: '/dashboard', label: '数据驾驶舱', icon: 'DataAnalysis', hint: 'Overview' },
    { path: '/sales', label: '销售记录', icon: 'Tickets', hint: 'Records' },
    { path: '/brands', label: '品牌与价格', icon: 'PriceTag', hint: 'Brands' },
    { path: '/import', label: '数据导入', icon: 'UploadFilled', hint: 'Import', roles: ['ADMIN'] },
    { path: '/users', label: '用户与权限', icon: 'UserFilled', hint: 'Users', roles: ['ADMIN'] }
  ]
  // 过滤规则：没有 roles 的菜单全部保留；有 roles 的菜单，只有当前用户角色在列表中才保留。
  // auth.user?.role 的可选链在用户信息尚未加载时返回 undefined，不会抛错，此时受限菜单自然不显示。
  return all.filter((item) => !item.roles || item.roles.includes(auth.user?.role))
})

// 当前路由是否使用深色外观：由路由 meta.dark 决定（驾驶舱为 true），结果传给根容器的 dark-mode 类。
const isDark = computed(() => Boolean(route.meta.dark))
// 侧栏头像里显示的单个字：取用户显示名的第一个字符，没有显示名时用字母 U 兜底。
const initial = computed(() => (auth.user?.displayName || 'U').slice(0, 1))

// 顶栏显示的“年月日 · 星期”文本。computed 会缓存结果，首次求值后直接复用，不会在每次渲染时反复创建日期。
const todayText = computed(() => {
  const now = new Date()
  // 星期数组的索引 0～6 正好对应 Date.getDay() 的星期日～星期六。
  const weekdays = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
  // getMonth() 返回 0～11，所以要 +1 才是日常使用的一月～十二月。
  return `${now.getFullYear()}年${now.getMonth() + 1}月${now.getDate()}日 · ${weekdays[now.getDay()]}`
})

// 退出登录：先调用仓库的 logout（内部无论后端是否成功都会清空本地登录状态），
// 然后弹出成功提示，并用 router.push 跳转到登录页。push 会留下历史记录，用户可用浏览器后退。
async function handleLogout() {
  await auth.logout()
  ElMessage.success('已安全退出')
  router.push('/login')
}
</script>

<template>
  <!-- 后台整体外壳：collapsed 控制侧栏折叠样式，isDark 为真时挂上 dark-mode 切换为驾驶舱的深色主题。 -->
  <div class="app-shell" :class="{ collapsed, 'dark-mode': isDark }">
    <!-- 左侧固定侧边栏：从上到下依次是品牌标识、角色过滤后的菜单、底部状态卡片与当前用户信息。 -->
    <aside class="sidebar">
      <div class="side-brand">
        <!-- 点击品牌标识回到驾驶舱；通过 :compact 把折叠状态传给孩子，收起时只留徽标不显示文字。 -->
        <router-link to="/dashboard" class="brand-link">
          <BrandMark :compact="collapsed" />
        </router-link>
      </div>

      <!-- 菜单分组标题只在展开状态显示，收起时不占用空间。 -->
      <div v-if="!collapsed" class="nav-caption">工作空间</div>
      <!-- 导航菜单：v-for 遍历当前用户可见的 navItems。
           :to 指定跳转地址；active 类用 route.path === item.path 判断当前页并高亮；
           收起后菜单文字被 v-if 隐藏，因此用 :title 提供鼠标悬停提示。 -->
      <nav class="nav-list">
        <router-link
          v-for="item in navItems"
          :key="item.path"
          :to="item.path"
          class="nav-item"
          :class="{ active: route.path === item.path }"
          :title="collapsed ? item.label : ''"
        >
          <!-- 图标：<component :is="item.icon"> 可以把字符串形式的图标名动态渲染成对应组件。 -->
          <span class="nav-icon"><el-icon :size="19"><component :is="item.icon" /></el-icon></span>
          <!-- 以下两块只在展开时显示：中文菜单名与右侧英文装饰小字。 -->
          <span v-if="!collapsed" class="nav-label">{{ item.label }}</span>
          <span v-if="!collapsed" class="nav-hint">{{ item.hint }}</span>
          <!-- 空的装饰占位节点，不参与交互，也不影响菜单点击。 -->
          <span class="nav-glow"></span>
        </router-link>
      </nav>

      <!-- 弹性占位：吃掉侧栏中间的剩余高度，把下面的状态卡片和用户信息压到底部。 -->
      <div class="side-spacer"></div>

      <!-- 底部状态卡片：纯展示的数据服务在线提示，侧栏收起时隐藏。 -->
      <div v-if="!collapsed" class="side-card">
        <div class="side-card-top">
          <span class="live-dot"></span>
          <span>数据服务在线</span>
        </div>
        <p>年度汇总 · 地区 · 季度 · 品牌</p>
        <div class="side-card-line"><i></i></div>
      </div>

      <!-- 当前登录用户区：头像始终显示，展开时再显示姓名、角色与用户名以及退出按钮。 -->
      <div class="side-user">
        <div class="avatar">{{ initial }}</div>
        <div v-if="!collapsed" class="user-meta">
          <strong>{{ auth.user?.displayName }}</strong>
          <span>{{ auth.user?.roleLabel }} · {{ auth.user?.username }}</span>
        </div>
        <!-- 退出按钮：点击后执行 handleLogout，清理会话并跳回登录页。 -->
        <button v-if="!collapsed" class="logout-btn" title="退出登录" @click="handleLogout">
          <el-icon :size="18"><SwitchButton /></el-icon>
        </button>
      </div>
    </aside>

    <!-- 右侧主舞台：顶部栏 + 页面内容区。它的左外边距与侧栏宽度联动，侧栏折叠时同步变小。 -->
    <section class="app-stage">
      <!-- 顶部栏：左侧是侧栏开关与面包屑，右侧是日期胶囊与当前角色标签。 -->
      <header class="topbar">
        <div class="top-left">
          <!-- 折叠/展开按钮：点击把 collapsed 取反；按钮图标和 title 提示随状态切换（Expand / Fold）。 -->
          <button class="collapse-btn" :title="collapsed ? '展开侧栏' : '收起侧栏'" @click="collapsed = !collapsed">
            <el-icon :size="19"><component :is="collapsed ? 'Expand' : 'Fold'" /></el-icon>
          </button>
          <!-- 面包屑：品牌根节点 / 当前页面标题（来自路由 meta.title）。 -->
          <div class="crumb">
            <span class="crumb-root">ETHER AUTO</span>
            <span class="crumb-slash">/</span>
            <span class="crumb-current">{{ route.meta.title }}</span>
          </div>
        </div>
        <div class="top-right">
          <!-- 今天日期与星期，文字来自计算属性 todayText。 -->
          <div class="date-chip">
            <el-icon><Calendar /></el-icon>
            <span>{{ todayText }}</span>
          </div>
          <!-- 当前登录用户的角色中文名。 -->
          <div class="role-chip">
            <span class="role-spark"></span>
            {{ auth.user?.roleLabel }}
          </div>
        </div>
      </header>

      <main class="app-main">
        <!-- 页面出口：作用域插槽把当前匹配到的路由组件解构为 Component，再渲染成动态组件。
             transition 的 name="page" 对应 global.css 中的页面过渡类；mode="out-in" 让旧页面先淡出再淡入新页面；
             :key="route.path" 保证不同地址使用独立的组件实例，切页时不会互相复用页面内的局部状态。 -->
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
/* 整体外壳：左右排列侧栏与主区域，最小高度铺满视口；浅色主题下以米白为底，右上角叠一层淡金色径向光晕。 */
.app-shell {
  display: flex;
  min-height: 100vh;
  background:
    radial-gradient(circle at 92% 0%, rgba(232, 192, 120, 0.09), transparent 28%),
    var(--cream);
}

/* 侧边栏：固定在视口左侧，宽度 262px；深蓝到近黑的纵向渐变背景，右侧有淡金描边，宽度变化带过渡动画。 */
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

/* 侧栏背景纹理：用 16px 间距的细点阵叠加在渐变上，并通过 mask-image 让纹理从上往下渐隐。 */
.sidebar::after {
  content: "";
  position: absolute;
  inset: 0;
  pointer-events: none;
  background-image: radial-gradient(rgba(255, 255, 255, 0.055) 0.7px, transparent 0.7px);
  background-size: 16px 16px;
  mask-image: linear-gradient(to bottom, black, transparent 52%);
}

/* 折叠状态：侧栏宽度收窄到 86px，同时缩小左右内边距；展开/收起时由 transition 平滑过渡。 */
.collapsed .sidebar {
  width: 86px;
  padding-left: 15px;
  padding-right: 15px;
}

/* 品牌区：留出高度和内边距，并设置 z-index: 1 让品牌标识显示在点阵纹理之上。 */
.side-brand {
  position: relative;
  z-index: 1;
  padding: 2px 8px 30px;
  min-height: 78px;
}

.brand-link {
  display: inline-block;
}

/* 通过 :deep 穿透 scoped 作用域，微调子组件 BrandMark 内部的文字：隐藏英文副标题并放大中文名与字距。 */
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

/* 导航分组标题与菜单列表：颜色为半透明蓝灰，纵向排列，每一项之间留 7px 间隔。 */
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

/* 单个菜单项：横向排列图标与文字，圆角 14px，默认半透明，悬停或激活时变亮。 */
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

/* 激活项左侧的金色竖条：绝对定位贴在左边缘，上下各留 13px，带金色发光阴影。 */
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

/* 菜单图标：固定 26px 宽并居中，默认淡金色，悬停时轻微放大。 */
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

/* 收起状态：菜单项不再左对齐，而是图标水平居中；文字全部由模板 v-if 隐藏。 */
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

/* 底部状态卡片：半透明玻璃质感的小面板，淡金描边；内部绿点带呼吸动画表示服务在线，底部进度条是装饰元素。 */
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

/* 用户信息区：横向排列头像、姓名角色和退出按钮，顶部用细分隔线与上方内容隔开。 */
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

/* 头像：金色渐变圆角方块，深色文字显示用户名首字。 */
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

/* 侧栏收起时隐藏用户文字与退出按钮，只保留居中头像。 */
.collapsed .side-user {
  justify-content: center;
  padding-left: 0;
  padding-right: 0;
}

/* 右侧主区域：占据剩余宽度；margin-left 预留固定侧栏的宽度，并随折叠状态在 262px / 86px 之间过渡。 */
.app-stage {
  flex: 1;
  min-width: 0;
  margin-left: 262px;
  transition: margin-left 0.28s cubic-bezier(0.4, 0, 0.2, 1);
}

.collapsed .app-stage {
  margin-left: 86px;
}

/* 顶部栏：吸附在视口顶部，高 78px；浅米白半透明背景叠模糊滤镜，让滚动的页面内容从下方透出。 */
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

/* 折叠按钮：38px 圆角方形按钮，边框与底色都很淡；悬停时底色变白、边框偏金。 */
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

/* 面包屑：水平排列品牌根、斜杠和当前页标题，根节点金色小号大写字母，当前页为深色加粗文字。 */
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

/* 顶栏右侧的两个胶囊标签（日期、角色）：统一样式为半透明白底、细边框、全圆角；角色标签额外使用暖金配色。 */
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

/* 页面内容区：至少占满“视口高度减去顶栏高度”，左右各留 36px、底部 42px 内边距。 */
.app-main {
  min-height: calc(100vh - 78px);
  padding: 0 36px 42px;
}

/* 驾驶舱深色主题：根容器挂上 .dark-mode 后，覆盖外壳背景、顶栏与按钮、面包屑、日期与角色标签的颜色。
   只影响布局外壳，页面内容自身的深色样式写在 DashboardView.vue 中。 */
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

/* 中等宽度（≤1100px）：缩小顶栏与内容区左右留白，并隐藏日期胶囊，给面包屑和角色标签腾出空间。 */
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

/* 窄屏（≤760px）：无论 collapsed 为何值，侧边栏都固定为 86px 的纯图标模式；
   隐藏品牌文字、菜单文字、状态卡片、用户信息与退出按钮，右侧主区域固定让出 86px。 */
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
