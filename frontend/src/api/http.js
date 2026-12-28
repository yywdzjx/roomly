import axios from 'axios'

export function normalizeError(error) {
  const response = error?.response
  if (!response) {
    return {
      status: 0,
      code: 'NETWORK_ERROR',
      detail: '网络异常，请稍后重试',
      fields: {},
      conflicts: []
    }
  }
  const data = response.data && typeof response.data === 'object' ? response.data : {}
  return {
    status: response.status,
    code: data.code || 'UNKNOWN_ERROR',
    detail: data.detail || data.title || '请求失败',
    fields: data.fields || {},
    conflicts: data.conflicts || []
  }
}

const http = axios.create({
  baseURL: '/api',
  timeout: 10000
})

http.interceptors.response.use(
  (response) => response,
  (error) => Promise.reject(normalizeError(error))
)

export default http
