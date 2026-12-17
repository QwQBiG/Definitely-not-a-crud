// 路由配置：定义每个页面地址对应哪个 Vue 组件，并通过全局守卫控制访问权限与页面标题。
import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
// 后台整体外壳：左侧导航 + 顶部栏，子路由页面渲染在它的 <router-view> 里。
import AppLayout from '@/layouts/AppLayout.vue'

// routes 是路由表，每一项描述一条地址规则。
// meta 是附加给路由的自定义信息：public 表示无需登录即可访问，title / subtitle 用于页面标题与说明，
// dark 表示该页启用深色外观，roles 表示只允许列出的角色进入。
// 除 AppLayout 外，页面组件都写成 () => import(...) 的懒加载函数：只有访问该地址时才下载并执行对应代码，
// 首屏不必加载全部页面文件。
const routes = [
  {
    // 登录页独立于后台外壳，不需要侧边栏与顶栏。
    path: '/login',
    name: 'login',
    component: () => import('@/views/LoginView.vue'),
    meta: { public: true, title: '登录' }
  },
  {
    // 根路径使用 AppLayout 作为父级布局，访问 / 时重定向到数据驾驶舱。
    path: '/',
    component: AppLayout,
    redirect: '/dashboard',
    // 子路由的 path 不带斜杠，会自动拼接父路径：dashboard → /dashboard。
    children: [
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/views/DashboardView.vue'),
        meta: { title: '数据驾驶舱', dark: true }
      },
      {
        path: 'sales',
        name: 'sales',
        component: () => import('@/views/SalesView.vue'),
        meta: { title: '销售记录', subtitle: '查询、维护每一个地区与季度的销售汇总' }
      },
      {
        path: 'brands',
        name: 'brands',
        component: () => import('@/views/BrandsView.vue'),
        meta: { title: '品牌与价格', subtitle: '维护品牌指导价、车型类别与提成规则' }
      },
      {
        path: 'import',
        name: 'import',
        component: () => import('@/views/ImportView.vue'),
        // roles: ['ADMIN'] 表示只有管理员可以进入；销售员即使手输地址也会被守卫送回驾驶舱。
        meta: { title: '数据导入', subtitle: '从 Excel 工作簿读取销量数据，先校验再入库', roles: ['ADMIN'] }
      },
      {
        path: 'users',
        name: 'users',
        component: () => import('@/views/UsersView.vue'),
        meta: { title: '用户与权限', subtitle: '管理可登录系统的账号与角色', roles: ['ADMIN'] }
      }
    ]
  },
  // 兜底路由：任何未定义的地址（pathMatch(.*)* 匹配任意剩余路径）都重定向到驾驶舱。
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

// 创建路由器：
// history 使用 createWebHistory()，地址是正常的 /dashboard 形式并可使用浏览器前进后退，刷新需服务器回退到 index.html；
// scrollBehavior 在每次切换页面后把滚动位置重置到顶部，避免新页面停留在上一页的滚动高度。
const router = createRouter({
  // BASE_URL 由 Vite 的 base 配置决定，保证部署在子路径时路由地址和静态资源前缀一致。
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

// 全局前置守卫：每次导航开始前执行，参数 to 是即将进入的目标路由。
// 返回 true 或什么都不返回表示放行；返回一个路径/路由对象表示改为跳转到该地址。
router.beforeEach((to) => {
  // 在守卫内部调用 useAuthStore()，此时 Pinia 已经由 main.js 安装完成。
  const auth = useAuthStore()
  // 公开页面（登录页）不要求登录：
  // 已登录用户访问 /login 时直接送去驾驶舱；其他公开访问一律放行。
  if (to.meta.public) {
    if (to.path === '/login' && auth.isLoggedIn) {
      return '/dashboard'
    }
    return true
  }
  // 受保护页面：没有登录令牌时跳到登录页，并把原本想访问的完整地址放进 query.redirect，
  // 登录成功后 LoginView 会读取它跳回原页面。
  if (!auth.isLoggedIn) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  // 角色校验：路由声明了 roles 而当前用户角色不在允许列表内（包括用户信息缺失的情况）时，
  // 统一退回驾驶舱，而不是显示无权限页面。
  if (to.meta.roles && !to.meta.roles.includes(auth.user?.role)) {
    return '/dashboard'
  }
  // 已登录且角色满足要求，正常放行。
  return true
})

// 全局后置钩子：导航确认后执行。根据目标路由的 meta.title 更新浏览器标签标题，
// 没有配置标题时用“工作台”，末尾统一加上品牌名。
router.afterEach((to) => {
  document.title = `${to.meta.title || '工作台'} · 以太汽车`
})

export default router
