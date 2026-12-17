import axios from 'axios'

const TOKEN_KEY = 'car_sales_token'
const USER_KEY = 'car_sales_user'

const http = axios.create({
  baseURL: '/api',
  timeout: 20000
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(
  (response) => response.data,
  (error) => {
    const status = error.response?.status
    let message = error.response?.data?.message
    if (!message && error.code === 'ECONNABORTED') {
      message = '请求超时，请检查后端服务是否正常运行'
    }
    if (!message) {
      message = status ? `请求失败（${status}）` : '无法连接服务器，请确认后端已经启动'
    }
    if (status === 401 && !String(error.config?.url || '').includes('/auth/login')) {
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
      if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
    }
    const wrapped = new Error(message)
    wrapped.status = status
    return Promise.reject(wrapped)
  }
)

export { TOKEN_KEY, USER_KEY }
export default http

