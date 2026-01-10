import axios, { type AxiosRequestConfig } from 'axios'

// ==================== 幂等性工具函数 ====================

/**
 * 生成 UUID v4
 */
function generateUUID(): string {
    return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
        const r = (Math.random() * 16) | 0
        const v = c === 'x' ? r : (r & 0x3) | 0x8
        return v.toString(16)
    })
}

/**
 * 生成随机 Nonce（32位随机字符串）
 */
function generateNonce(): string {
    const chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789'
    let result = ''
    for (let i = 0; i < 32; i++) {
        result += chars.charAt(Math.floor(Math.random() * chars.length))
    }
    return result
}

/**
 * 请求去重管理器
 * 防止短时间内重复发送相同的写操作请求
 */
const pendingRequests = new Map<string, boolean>()

function generateRequestKey(config: AxiosRequestConfig): string {
    const method = config.method?.toUpperCase() || 'GET'
    const url = config.url || ''
    const data = config.data ? JSON.stringify(config.data) : ''
    return `${method}:${url}:${data}`
}

function isWriteMethod(method: string | undefined): boolean {
    const m = method?.toUpperCase()
    return m === 'POST' || m === 'PUT' || m === 'DELETE' || m === 'PATCH'
}

// ==================== Axios 实例配置 ====================

const http = axios.create({
    baseURL: 'http://localhost:8081', // Backend URL
    timeout: 10000,
})

const controller = new AbortController()

// ==================== 请求拦截器：附加 Token + 幂等性 Header ====================
http.interceptors.request.use(
    (config) => {
        // 1. 附加 JWT Token
        const token = localStorage.getItem('accessToken')
        if (token) {
            config.headers.Authorization = `Bearer ${token}`
        }

        // 2. 对写操作添加幂等性 Header
        if (isWriteMethod(config.method)) {
            // 请求去重检查
            const requestKey = generateRequestKey(config)
            if (pendingRequests.has(requestKey)) {
                console.warn('[http] 检测到重复请求，已拦截:', requestKey)
                return Promise.reject(new axios.Cancel('请勿重复提交'))
            }
            pendingRequests.set(requestKey, true)

            // 自动生成幂等性 Header
            const requestId = generateUUID()
            const nonce = generateNonce()
            const timestamp = Date.now().toString()

            config.headers['X-Request-Id'] = requestId
            config.headers['X-Nonce'] = nonce
            config.headers['X-Timestamp'] = timestamp

            console.debug('[http] 幂等性 Header:', { requestId, nonce, timestamp })

                // 在请求完成后清理 pending 状态
                // 通过 config 传递 key，在响应拦截器中清理
                ; (config as any).__requestKey = requestKey
        }

        return config
    },
    (error) => Promise.reject(error)
)

// ==================== 响应拦截器：Token 刷新 + 请求去重清理 ====================
let isRefreshing = false
let refreshSubscribers: ((token: string) => void)[] = []

function onRefreshed(token: string) {
    refreshSubscribers.forEach((cb) => cb(token))
    refreshSubscribers = []
}

function addSubscriber(cb: (token: string) => void) {
    refreshSubscribers.push(cb)
}

/**
 * 清理 pending 请求状态
 */
function cleanupPendingRequest(config: any) {
    if (config?.__requestKey) {
        pendingRequests.delete(config.__requestKey)
    }
}

http.interceptors.response.use(
    (response) => {
        // 请求成功，清理 pending 状态
        cleanupPendingRequest(response.config)
        return response
    },
    async (error) => {
        const { config, response } = error
        const originalRequest = config

        // 无论成功失败，都要清理 pending 状态
        cleanupPendingRequest(config)

        // 特殊处理：409 Conflict（幂等冲突）
        if (response && response.status === 409) {
            console.warn('[http] 检测到幂等冲突（409）:', response.data?.message)
            // 可以在这里弹出提示：请勿重复提交
            return Promise.reject({
                ...error,
                isIdempotentConflict: true,
                message: response.data?.message || '请勿重复提交，请稍后查看处理结果'
            })
        }

        // 处理 401 Unauthorized，尝试刷新 Token
        if (response && response.status === 401) {
            if (isRefreshing) {
                // If already refreshing, wait for new token
                return new Promise((resolve) => {
                    addSubscriber((token) => {
                        originalRequest.headers.Authorization = `Bearer ${token}`
                        resolve(http(originalRequest))
                    })
                })
            }

            originalRequest._retry = true
            isRefreshing = true

            try {
                const refreshToken = localStorage.getItem('refreshToken')
                if (!refreshToken) {
                    throw new Error('No refresh token')
                }

                // Call refresh endpoint
                const r = await axios.post('http://localhost:8081/api/auth/refresh', { refreshToken }, {
                    signal: controller.signal
                })

                const newAccessToken = r.data.accessToken
                localStorage.setItem('accessToken', newAccessToken)

                isRefreshing = false
                onRefreshed(newAccessToken)

                originalRequest.headers.Authorization = `Bearer ${newAccessToken}`
                return http(originalRequest)

            } catch (refreshError) {
                isRefreshing = false
                localStorage.clear()
                window.location.href = '/login'
                return Promise.reject(refreshError)
            }
        }

        return Promise.reject(error)
    }
)

export default http
