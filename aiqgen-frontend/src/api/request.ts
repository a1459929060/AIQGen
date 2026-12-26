import axios from 'axios'
import type { AxiosRequestConfig, AxiosResponse } from 'axios'
import { ElMessage } from 'element-plus'

/** 后端统一响应结构（约束规范 §2.2） */
export interface ApiResult<T = unknown> {
  code: number
  message: string
  data: T
}

/** 分页响应结构（约束规范 §2.4） */
export interface PageResult<T> {
  list: T[]
  total: string // Long 序列化为字符串，用 Number() 转换后使用
  page: number
  size: number
}

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 65000
})

// 请求拦截：附加 JWT
request.interceptors.request.use((config) => {
  const token = localStorage.getItem('aiqgen_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截：统一错误码处理（约束规范 §2.3、§5）
request.interceptors.response.use(
  (response) => {
    const res = response.data as ApiResult
    if (res.code !== 0) {
      if (res.code === 40100 || res.code === 40101) {
        localStorage.removeItem('aiqgen_token')
        ElMessage.error(res.message || '登录已过期，请重新登录')
        if (window.location.pathname !== '/login') {
          window.location.href = '/login'
        }
      } else if (res.code === 42900) {
        ElMessage.warning(res.message || '调用配额已用尽')
      } else {
        ElMessage.error(res.message || '请求失败')
      }
      return Promise.reject(new Error(res.message || `业务错误码 ${res.code}`))
    }
    // 解包：调用方直接拿到 data（类型由 get/post 等包装函数负责）
    return res.data as unknown as AxiosResponse
  },
  (error) => {
    // HTTP 错误（4xx/5xx）时后端仍返回 Result JSON，优先展示后端 message
    const data = error?.response?.data
    const message =
      data && typeof data === 'object' && data.message
        ? data.message
        : error.message || '网络异常，请稍后重试'

    if (error?.response?.status === 401) {
      localStorage.removeItem('aiqgen_token')
      ElMessage.error(message || '登录已过期，请重新登录')
      if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
    } else {
      ElMessage.error(message)
    }
    return Promise.reject(error)
  }
)

/** 类型封装：请求返回时直接是 data 层 */
export function get<T>(url: string, params?: object, config?: AxiosRequestConfig): Promise<T> {
  return request.get(url, { params, ...config }) as unknown as Promise<T>
}

export function post<T>(url: string, data?: object, config?: AxiosRequestConfig): Promise<T> {
  return request.post(url, data, config) as unknown as Promise<T>
}

export function put<T>(url: string, data?: object, config?: AxiosRequestConfig): Promise<T> {
  return request.put(url, data, config) as unknown as Promise<T>
}

export function del<T>(url: string, config?: AxiosRequestConfig): Promise<T> {
  return request.delete(url, config) as unknown as Promise<T>
}

export default request
