// 接口清单：把后端每个 REST 接口包装成一个具名函数，页面通过函数名表达“要做什么”，
// 而不必关心请求方法、URL 和参数放在哪里。所有函数的返回值都是 http.js 拆包后的响应体。
import http from './http'

// 认证接口。
// data：{ username, password }，用于换取登录令牌；me：用当前令牌查询登录者信息；logout：通知后端注销。
export const authApi = {
  // POST /api/auth/login，请求体是登录表单，成功返回 { token, user }。
  login: (data) => http.post('/auth/login', data),
  // GET /api/auth/me，返回当前令牌对应的用户对象，用于刷新页面后同步最新角色与姓名。
  me: () => http.get('/auth/me'),
  // POST /api/auth/logout，通知后端使当前会话失效。
  logout: () => http.post('/auth/logout')
}

// 统计接口。
// params 例如 { sortBy: 'salesAmount', order: 'desc' }，会拼在地址后作为查询条件，返回驾驶舱的全部统计数据。
export const statsApi = {
  dashboard: (params) => http.get('/statistics/dashboard', { params })
}

// 销售记录接口。
// list 的 params 包含分页、排序与筛选条件；create / update 的 data 是一条销售记录的字段；
// update 与 remove 需要把记录 id 拼进地址，指明操作哪一条记录。
export const salesApi = {
  // GET /api/sales?page=1&pageSize=10...，返回 { items: 当前页记录, total: 总条数 }。
  list: (params) => http.get('/sales', { params }),
  // POST /api/sales，新增一条记录，返回后端生成后的记录（含自动生成的编号）。
  create: (data) => http.post('/sales', data),
  // PUT /api/sales/{id}，整条更新指定记录。
  update: (id, data) => http.put(`/sales/${id}`, data),
  // DELETE /api/sales/{id}，删除指定记录。
  remove: (id) => http.delete(`/sales/${id}`)
}

// 品牌接口：品牌列表同时被品牌页、销售页的筛选下拉使用。
// list 无参数返回全部品牌；create / update 提交品牌名称、指导价与车型类别；remove 删除指定品牌。
export const brandApi = {
  list: () => http.get('/brands'),
  create: (data) => http.post('/brands', data),
  update: (id, data) => http.put(`/brands/${id}`, data),
  remove: (id) => http.delete(`/brands/${id}`)
}

// 用户管理接口：查询全部账号，以及新增、修改、删除指定账号。
// 修改时 data 里不带口令字段表示保持原口令不变。
export const userApi = {
  list: () => http.get('/users'),
  create: (data) => http.post('/users', data),
  update: (id, data) => http.put(`/users/${id}`, data),
  remove: (id) => http.delete(`/users/${id}`)
}

// Excel 导入接口：上传的是文件，所以用 FormData 组装 multipart/form-data 请求体。
// 两个接口都在表单的 file 字段里放同一个工作簿文件；浏览器会自动设置分隔边界，无需手写 Content-Type。
export const importApi = {
  // 预检：只解析并校验，不写数据库。返回总行数、有效/无效行数以及逐行明细，供用户确认。
  preview: (file) => {
    const form = new FormData()
    form.append('file', file)
    return http.post('/import/sales/preview', form)
  },
  // 正式入库：后端在事务中写入通过校验的记录，返回新增、更新、失败条数与批次号。
  commit: (file) => {
    const form = new FormData()
    form.append('file', file)
    return http.post('/import/sales/commit', form)
  }
}

// 导出销售记录：接口返回的是二进制 Excel 文件而不是 JSON，所以单独用 blob 接收。
// 浏览器不能直接“保存”内存里的二进制，这里用看不见的 <a download> 触发下载：
// 1. createObjectURL(blob) 生成临时地址；2. 创建 a 标签并设置地址与建议文件名；
// 3. 临时插入页面后 click() 触发浏览器下载；4. 移除标签并释放临时地址，避免内存泄漏。
// 调用方 await 这个函数，等到点击下载这一步完成即可在 finally 里恢复按钮状态。
export const exportSales = async () => {
  const blob = await http.get('/export/sales', { responseType: 'blob' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = '销售记录.xlsx'
  document.body.appendChild(link)
  link.click()
  link.remove()
  URL.revokeObjectURL(url)
}
