// HTTP 基础设施：统一配置 axios 实例、自动携带登录令牌、整理错误信息并处理登录过期。
import axios from 'axios'

// 浏览器本地存储里保存登录令牌和用户信息时使用的键名。
// 单独导出常量，让状态仓库 stores/auth.js 读写的是同一组键。
const TOKEN_KEY = 'car_sales_token'
const USER_KEY = 'car_sales_user'

// 创建项目专用的 axios 实例，所有接口调用都基于它。
// baseURL 为 /api：开发时由 Vite 代理、部署时由服务器转发到后端，前端只写相对路径即可。
// timeout 为 20000 毫秒：请求超过 20 秒仍未返回就按超时失败处理，避免按钮一直转圈。
const http = axios.create({
  // 本地开发和 Vite 代理使用 /api；构建到主域名的子路径时由 VITE_API_BASE 注入完整前缀。
  baseURL: import.meta.env.VITE_API_BASE || '/api',
  timeout: 20000
})

// 请求拦截器：每个请求真正发出之前都会先经过这里。
// 输入 config 是本次请求的配置对象；输出（返回）的 config 才是最终发出去的请求。
// 如果本地存有令牌，就放进 Authorization 请求头，格式为 "Bearer 令牌"，
// 后端据此识别当前用户；没有令牌（如未登录）则原样放行，由后端返回 401。
http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截器：统一拆包成功响应，并把失败原因整理成页面可以直接展示的 Error。
// 成功回调返回 response.data，于是业务代码里 await authApi.login(...) 得到的就是后端返回的数据体，
// 不需要每次再写 .data。
http.interceptors.response.use(
  (response) => response.data,
  (error) => {
    // 失败回调：优先取后端返回的 message；error.response 在完全连不上服务器时可能不存在，
    // 所以用可选链 ?. 逐层读取，取不到也不会抛异常。
    const status = error.response?.status
    let message = error.response?.data?.message
    // 后端没给说明但错误码是 ECONNABORTED，说明请求超过了上面设置的 20 秒，给出超时提示。
    if (!message && error.code === 'ECONNABORTED') {
      message = '请求超时，请检查后端服务是否正常运行'
    }
    // 仍没有说明时分两种情况：有 HTTP 状态码（如 500、404）就显示状态码；
    // 连状态码都没有，通常是网络断开或后端没启动。
    if (!message) {
      message = status ? `请求失败（${status}）` : '无法连接服务器，请确认后端已经启动'
    }
    // 401 表示令牌无效或已过期：清掉本地登录信息并跳回登录页。
    // 登录接口本身的 401 只是账号或口令不对，不在这里跳转，交给登录页显示错误。
    if (status === 401 && !String(error.config?.url || '').includes('/auth/login')) {
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
      // 已经在登录页时无需重复跳转，避免页面刷新循环。
      if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
    }
    // 新建一个只带 message 的 Error 交给调用方，并把 HTTP 状态码挂在 status 上备用。
    // 这样 catch 里统一用 error.message 就能拿到刚才整理好的中文说明。
    const wrapped = new Error(message)
    wrapped.status = status
    return Promise.reject(wrapped)
  }
)

// 导出键名常量（供状态仓库使用）和配置好的 axios 实例（供 api/index.js 使用）。
export { TOKEN_KEY, USER_KEY }
export default http
