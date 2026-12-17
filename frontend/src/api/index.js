import http from './http'

export const authApi = {
  login: (data) => http.post('/auth/login', data),
  me: () => http.get('/auth/me'),
  logout: () => http.post('/auth/logout')
}

export const statsApi = {
  dashboard: (params) => http.get('/statistics/dashboard', { params })
}

export const salesApi = {
  list: (params) => http.get('/sales', { params }),
  create: (data) => http.post('/sales', data),
  update: (id, data) => http.put(`/sales/${id}`, data),
  remove: (id) => http.delete(`/sales/${id}`)
}

export const brandApi = {
  list: () => http.get('/brands'),
  create: (data) => http.post('/brands', data),
  update: (id, data) => http.put(`/brands/${id}`, data),
  remove: (id) => http.delete(`/brands/${id}`)
}

export const userApi = {
  list: () => http.get('/users'),
  create: (data) => http.post('/users', data),
  update: (id, data) => http.put(`/users/${id}`, data),
  remove: (id) => http.delete(`/users/${id}`)
}

export const importApi = {
  preview: (file) => {
    const form = new FormData()
    form.append('file', file)
    return http.post('/import/sales/preview', form)
  },
  commit: (file) => {
    const form = new FormData()
    form.append('file', file)
    return http.post('/import/sales/commit', form)
  }
}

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

