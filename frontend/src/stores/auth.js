// 登录状态仓库：集中管理“当前是谁在登录”，并让内存状态与 localStorage 保持同步。
// 这样刷新页面后仍能恢复登录，不同页面也能读到同一份用户信息。
import { defineStore } from 'pinia'
import { authApi } from '@/api'
import { TOKEN_KEY, USER_KEY } from '@/api/http'

// 从 localStorage 读取缓存的用户对象。
// 存储的是 JSON 字符串，需要 JSON.parse 还原；若内容被手动改坏导致解析失败，
// catch 返回 null，让应用按“未登录用户”继续运行而不是白屏。
function readUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || 'null')
  } catch {
    return null
  }
}

// defineStore 的第一个参数是仓库唯一标识，第二个参数用选项式写法描述 state / getters / actions。
export const useAuthStore = defineStore('auth', {
  // state 是一个返回初始状态的函数。每次创建仓库时读取本地缓存：
  // token 为请求凭证，没有时用空字符串；user 为 { id, username, displayName, role, roleLabel, enabled } 等字段或 null。
  state: () => ({
    token: localStorage.getItem(TOKEN_KEY) || '',
    user: readUser()
  }),
  getters: {
    // 是否已登录：只要存在非空 token 就认为已登录，路由守卫据此决定能否进入业务页面。
    isLoggedIn: (state) => Boolean(state.token),
    // 是否为管理员：只有用户角色为 ADMIN 才为 true，用于显示管理入口与操作按钮。
    isAdmin: (state) => state.user?.role === 'ADMIN'
  },
  actions: {
    // 登录：输入 form（含用户名与口令），先调用后端认证，成功拿到 data.token 与 data.user。
    // 先把两者写入仓库内存状态，再持久化到 localStorage；返回 data.user 给登录页用于显示欢迎语。
    // 若接口失败会抛出错误，由调用方捕获展示，不会改动当前状态。
    async login(form) {
      const data = await authApi.login(form)
      this.token = data.token
      this.user = data.user
      localStorage.setItem(TOKEN_KEY, data.token)
      localStorage.setItem(USER_KEY, JSON.stringify(data.user))
      return data.user
    },
    // 清空登录状态：同时清内存和本地缓存，不发送任何请求；退出登录和登录失效时都调用它。
    clear() {
      this.token = ''
      this.user = null
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    },
    // 退出登录：先尽量通知后端注销会话；即使请求失败（例如令牌早已过期）也忽略错误，
    // 在 finally 里无条件清理本地状态，保证用户总能退出到未登录状态。
    async logout() {
      try {
        await authApi.logout()
      } catch {
        // 即使令牌已经过期，也照常清理本地登录状态。
      } finally {
        this.clear()
      }
    },
    // 刷新当前用户：用当前令牌重新查询后端，拿到最新的姓名、角色、启用状态等，
    // 更新内存中的 user 并同步到本地缓存，最后把最新用户对象返回给调用方。
    // 令牌失效时此处会抛出错误，由调用方决定如何处理。
    async refreshUser() {
      const user = await authApi.me()
      this.user = user
      localStorage.setItem(USER_KEY, JSON.stringify(user))
      return user
    }
  }
})
