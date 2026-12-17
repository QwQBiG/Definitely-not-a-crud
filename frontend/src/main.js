// 应用入口：创建 Vue 根实例，依次装好状态、路由和界面组件库，最后挂到页面节点上。
import { createApp } from 'vue'
// Pinia：集中存放登录令牌与用户信息，供路由守卫和各个页面共享读取。
import { createPinia } from 'pinia'
// Element Plus：提供按钮、输入框、表格、弹窗、消息提示等界面组件。
import ElementPlus from 'element-plus'
// 先引入组件库样式，后面引入的 global.css 才能在这套样式之上覆盖主题变量。
import 'element-plus/dist/index.css'
// 中文语言包：让分页、表格空状态、日期选择器等内置文字显示为简体中文。
import zhCn from 'element-plus/es/locale/lang/zh-cn'
// 一次性导入全部图标组件，后面循环注册，模板中可直接写 <User />、<EditPen /> 等标签。
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
// 根组件 App.vue，内部只有一个 <router-view />，负责显示当前路由匹配到的页面。
import App from './App.vue'
// 项目路由实例：维护“地址 → 页面组件”的映射表，并执行登录与角色校验。
import router from './router'
// 全局样式：颜色变量、重置样式、Element Plus 主题微调和页面切换动画。
import './styles/global.css'

// 用根组件创建应用实例；后续的图标、状态、路由、组件库都要注册到这个实例上。
const app = createApp(App)
// Object.entries 把图标模块拆成一组组 [图标名, 图标组件]；循环调用 app.component 全局注册，
// 这样任意页面都能直接用图标名作为标签名，不必在每个文件里单独 import。
for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}
// 启用 Pinia。组件里的 useAuthStore() 会从应用实例上取得这份状态仓库。
app.use(createPinia())
// 启用 Vue Router，接管地址栏变化，并让 <router-view>、<router-link> 生效。
app.use(router)
// 启用 Element Plus，并指定中文语言包，统一各组件内置提示的显示语言。
app.use(ElementPlus, { locale: zhCn })
// 把根组件渲染到 index.html 里 id="app" 的容器中；执行完这一行页面才开始呈现。
app.mount('#app')
