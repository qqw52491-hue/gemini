package com.medical.backend.config;

import com.medical.backend.aspect.IdempotentTokenAspect;
import com.medical.backend.aspect.RateLimitAspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.HashMap;
import java.util.Map;

/**
 * 全局异常处理器
 * 
 * 处理以下异常：
 * - IdempotentException: 幂等校验失败
 * - RateLimitExceededException: 限流
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * 处理幂等异常
     */
    @ExceptionHandler(IdempotentTokenAspect.IdempotentException.class)
    public ResponseEntity<Map<String, Object>> handleIdempotentException(
            IdempotentTokenAspect.IdempotentException ex) {
        log.warn("幂等校验失败: {}", ex.getMessage());

        Map<String, Object> body = new HashMap<>();
        body.put("success", false);
        body.put("code", ex.getStatus().value());
        body.put("message", ex.getMessage());
        body.put("error", "IDEMPOTENT_ERROR");

        return ResponseEntity.status(ex.getStatus()).body(body);
    }

    /**
     * 处理限流异常
     */
    @ExceptionHandler(RateLimitAspect.RateLimitExceededException.class)
    public ResponseEntity<Map<String, Object>> handleRateLimitException(
            RateLimitAspect.RateLimitExceededException ex) {
        log.warn("限流: {}", ex.getMessage());

        Map<String, Object> body = new HashMap<>();
        body.put("success", false);
        body.put("code", HttpStatus.TOO_MANY_REQUESTS.value());
        body.put("message", ex.getMessage());
        body.put("error", "RATE_LIMIT_EXCEEDED");

        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(body);
    }

    /**
     * 处理熔断器打开异常 (CircuitBreaker Open)
     * 当配置了 fallback 时此异常会被 catch 住走 fallback
     * 只有当没有 fallback 或 fallback 也失败时才会抛出到这里
     */
    @ExceptionHandler(io.github.resilience4j.circuitbreaker.CallNotPermittedException.class)
    public ResponseEntity<Map<String, Object>> handleCircuitBreakerOpenException(
            io.github.resilience4j.circuitbreaker.CallNotPermittedException ex) {
        log.warn("熔断器已打开，拒绝访问: {}", ex.getMessage());

        Map<String, Object> body = new HashMap<>();
        body.put("success", false);
        body.put("code", HttpStatus.SERVICE_UNAVAILABLE.value());
        body.put("message", "服务暂时不可用，请稍后重试");
        body.put("error", "CIRCUIT_BREAKER_OPEN");

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }

    /**
     * 处理通用异常
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGenericException(Exception ex) {
        log.error("未处理的异常: ", ex);

        Map<String, Object> body = new HashMap<>();
        body.put("success", false);
        body.put("code", HttpStatus.INTERNAL_SERVER_ERROR.value());
        body.put("message", "服务器内部错误");
        body.put("error", "INTERNAL_ERROR");

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }
}
