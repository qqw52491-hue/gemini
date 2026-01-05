package com.medical.backend.aspect;

import com.medical.backend.annotation.IdempotentToken;
import com.medical.backend.service.IdempotentTokenService;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.lang.reflect.Method;

/**
 * 幂等令牌切面 - 处理 @IdempotentToken 注解
 * 
 * 执行顺序：在 RateLimitAspect 之后执行（Order值更大）
 * 
 * 工作流程：
 * 1. 从 Reactor Context 获取 ServerWebExchange
 * 2. 提取请求头中的幂等Token
 * 3. 验证Token有效性（格式、时间戳、签名）
 * 4. 原子消费Token（GETDEL）
 * 5. 验证通过则执行业务逻辑
 * 
 * 注意：此切面与 IdempotentTokenFilter 功能重叠，二选一即可：
 * - Filter：全局拦截所有写请求，粗粒度控制
 * - Aspect：按注解控制特定接口，细粒度控制
 */
@Aspect
@Component
@Order(100) // 在 RateLimitAspect 之后执行
public class IdempotentTokenAspect {

    private static final Logger log = LoggerFactory.getLogger(IdempotentTokenAspect.class);

    // Reactor Context 中存储 ServerWebExchange 的 Key
    public static final String EXCHANGE_CONTEXT_KEY = "serverWebExchange";

    @Autowired
    private IdempotentTokenService idempotentTokenService;

    @Around("@annotation(com.medical.backend.annotation.IdempotentToken)")
    public Object checkIdempotentToken(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        IdempotentToken annotation = method.getAnnotation(IdempotentToken.class);

        // 如果方法上没有注解，检查类级别注解
        if (annotation == null) {
            annotation = method.getDeclaringClass().getAnnotation(IdempotentToken.class);
        }

        if (annotation == null) {
            // 不应该发生，但以防万一
            return joinPoint.proceed();
        }

        final IdempotentToken config = annotation;
        String methodName = method.getDeclaringClass().getSimpleName() + "." + method.getName();

        // 使用 Mono.deferContextual 获取 Reactor Context
        return Mono.deferContextual(ctx -> {
            // 尝试从 Context 获取 ServerWebExchange
            ServerWebExchange exchange = ctx.getOrDefault(EXCHANGE_CONTEXT_KEY, null);

            String token = null;
            if (exchange != null) {
                token = exchange.getRequest().getHeaders().getFirst(config.headerName());
            }

            // 检查是否携带Token
            if (token == null || token.isEmpty()) {
                if (config.required()) {
                    log.warn("幂等校验失败: 缺少Token, method={}", methodName);
                    return Mono.error(new IdempotentException(
                            HttpStatus.BAD_REQUEST,
                            config.missingTokenMessage()));
                } else {
                    // 不强制要求，跳过校验
                    log.debug("幂等校验跳过: 未携带Token且非强制, method={}", methodName);
                    return proceedWithJoinPoint(joinPoint);
                }
            }

            final String finalToken = token;

            // 异步验证并消费Token
            return Mono.fromCallable(() -> idempotentTokenService.consumeToken(finalToken))
                    .subscribeOn(Schedulers.boundedElastic())
                    .flatMap(valid -> {
                        if (valid) {
                            log.debug("幂等校验通过: method={}", methodName);
                            return proceedWithJoinPoint(joinPoint);
                        } else {
                            log.warn("幂等校验失败: Token无效或已使用, method={}", methodName);
                            return Mono.error(new IdempotentException(
                                    HttpStatus.CONFLICT,
                                    config.message()));
                        }
                    });
        });
    }

    /**
     * 执行目标方法并处理返回值
     */
    private Mono<?> proceedWithJoinPoint(ProceedingJoinPoint joinPoint) {
        try {
            Object result = joinPoint.proceed();
            if (result instanceof Mono) {
                return (Mono<?>) result;
            } else {
                return Mono.justOrEmpty(result);
            }
        } catch (Throwable e) {
            return Mono.error(e);
        }
    }

    /**
     * 幂等异常 - 包含HTTP状态码和错误消息
     */
    public static class IdempotentException extends RuntimeException {
        private final HttpStatus status;

        public IdempotentException(HttpStatus status, String message) {
            super(message);
            this.status = status;
        }

        public HttpStatus getStatus() {
            return status;
        }
    }
}
