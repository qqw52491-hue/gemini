import { ref, type Ref } from 'vue'

/**
 * 提交按钮防抖 Hook
 * 
 * 使用方式：
 * ```vue
 * <script setup>
 * import { useSubmitGuard } from '@/utils/useSubmitGuard'
 * 
 * const { isSubmitting, submitWithGuard } = useSubmitGuard()
 * 
 * async function handleSubmit() {
 *   await submitWithGuard(async () => {
 *     await api.createOrder(data)
 *   })
 * }
 * </script>
 * 
 * <template>
 *   <button @click="handleSubmit" :disabled="isSubmitting">
 *     {{ isSubmitting ? '提交中...' : '提交' }}
 *   </button>
 * </template>
 * ```
 */
export function useSubmitGuard(options?: {
    /** 最小提交间隔（毫秒），防止快速连点 */
    minInterval?: number
    /** 成功后的冷却时间（毫秒），防止短时间内再次提交 */
    successCooldown?: number
}) {
    const opts = {
        minInterval: 300,
        successCooldown: 1000,
        ...options
    }

    const isSubmitting: Ref<boolean> = ref(false)
    const lastSubmitTime: Ref<number> = ref(0)

    /**
     * 带防护的提交函数
     * @param fn 实际的提交逻辑
     * @param onError 可选的错误处理函数
     */
    async function submitWithGuard<T>(
        fn: () => Promise<T>,
        onError?: (error: any) => void
    ): Promise<T | undefined> {
        // 1. 检查是否正在提交
        if (isSubmitting.value) {
            console.warn('[submitGuard] 请求正在处理中，请稍候')
            return undefined
        }

        // 2. 检查提交间隔
        const now = Date.now()
        if (now - lastSubmitTime.value < opts.minInterval) {
            console.warn('[submitGuard] 操作过于频繁，请稍候')
            return undefined
        }

        // 3. 开始提交
        isSubmitting.value = true
        lastSubmitTime.value = now

        try {
            const result = await fn()

            // 成功后设置冷却时间
            setTimeout(() => {
                isSubmitting.value = false
            }, opts.successCooldown)

            return result
        } catch (error: any) {
            isSubmitting.value = false

            // 检查是否是幂等冲突
            if (error.isIdempotentConflict) {
                console.warn('[submitGuard] 检测到幂等冲突:', error.message)
                // 可以在这里显示全局 Toast 提示
            }

            if (onError) {
                onError(error)
            } else {
                throw error
            }
        }
    }

    /**
     * 手动重置提交状态
     */
    function reset() {
        isSubmitting.value = false
        lastSubmitTime.value = 0
    }

    return {
        /** 是否正在提交 */
        isSubmitting,
        /** 带防护的提交函数 */
        submitWithGuard,
        /** 手动重置 */
        reset
    }
}

/**
 * 创建防抖函数
 * 用于普通函数的防抖
 */
export function useDebounce<T extends (...args: any[]) => any>(
    fn: T,
    delay: number = 300
): (...args: Parameters<T>) => void {
    let timeoutId: ReturnType<typeof setTimeout> | null = null

    return (...args: Parameters<T>) => {
        if (timeoutId) {
            clearTimeout(timeoutId)
        }
        timeoutId = setTimeout(() => {
            fn(...args)
            timeoutId = null
        }, delay)
    }
}

/**
 * 创建节流函数
 * 用于限制函数调用频率
 */
export function useThrottle<T extends (...args: any[]) => any>(
    fn: T,
    interval: number = 300
): (...args: Parameters<T>) => void {
    let lastTime = 0

    return (...args: Parameters<T>) => {
        const now = Date.now()
        if (now - lastTime >= interval) {
            fn(...args)
            lastTime = now
        }
    }
}
