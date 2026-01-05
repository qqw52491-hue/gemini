package com.medical.backend.aspect;

import com.medical.backend.annotation.IdempotentDB;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * 数据库幂等切面 - 处理 @IdempotentDB 注解
 * 
 * 工作流程：
 * 1. 执行业务方法（正常流程）
 * 2. 如果抛出 DuplicateKeyException（唯一键冲突）
 * 3. 捕获异常，返回"已处理"响应
 * 
 * 支持的异常：
 * - org.springframework.dao.DuplicateKeyException
 * - 以及其他唯一约束相关的 SQL 异常
 */
@Aspect
@Component
@Order(200) // 在其他切面之后执行，让业务逻辑先跑
public class IdempotentDBAspect {

    private static final Logger log = LoggerFactory.getLogger(IdempotentDBAspect.class);

    @Around("@annotation(com.medical.backend.annotation.IdempotentDB)")
    public Object handleIdempotentDB(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        IdempotentDB annotation = method.getAnnotation(IdempotentDB.class);

        String methodName = method.getDeclaringClass().getSimpleName() + "." + method.getName();

        try {
            Object result = joinPoint.proceed();

            // 如果返回的是 Mono，需要包装处理异常
            if (result instanceof Mono) {
                @SuppressWarnings("unchecked")
                Mono<Object> mono = (Mono<Object>) result;
                return mono.onErrorResume(throwable -> handleException(throwable, annotation, methodName));
            }

            return result;
        } catch (Throwable e) {
            // 同步方法的异常处理
            if (isDuplicateKeyException(e)) {
                log.info("数据库幂等命中: method={}, 唯一键冲突，返回已处理结果", methodName);
                return buildIdempotentResponse(annotation);
            }
            throw e;
        }
    }

    /**
     * 处理 Mono 中的异常
     */
    private Mono<Object> handleException(Throwable throwable, IdempotentDB annotation, String methodName) {
        if (isDuplicateKeyException(throwable)) {
            log.info("数据库幂等命中: method={}, 唯一键冲突，返回已处理结果", methodName);
            return Mono.just(buildIdempotentResponse(annotation));
        }
        // 其他异常继续抛出
        return Mono.error(throwable);
    }

    /**
     * 判断是否是唯一键冲突异常
     */
    private boolean isDuplicateKeyException(Throwable e) {
        // Spring 的统一异常
        if (e instanceof DuplicateKeyException) {
            return true;
        }

        // 检查 cause 链
        Throwable cause = e.getCause();
        while (cause != null) {
            if (cause instanceof DuplicateKeyException) {
                return true;
            }
            // MySQL 的唯一键冲突错误码: 1062
            if (cause.getMessage() != null &&
                    (cause.getMessage().contains("Duplicate entry") ||
                            cause.getMessage().contains("1062") ||
                            cause.getMessage().contains("unique constraint") ||
                            cause.getMessage().contains("UNIQUE"))) {
                return true;
            }
            cause = cause.getCause();
        }

        // 检查异常消息
        String message = e.getMessage();
        if (message != null) {
            return message.contains("Duplicate entry") ||
                    message.contains("unique constraint") ||
                    message.contains("UNIQUE") ||
                    message.contains("1062");
        }

        return false;
    }

    /**
     * 构建幂等响应
     */
    private ResponseEntity<Map<String, Object>> buildIdempotentResponse(IdempotentDB annotation) {
        Map<String, Object> body = new HashMap<>();
        body.put("success", true);
        body.put("code", annotation.statusCode());
        body.put("message", annotation.message());
        body.put("idempotent", true); // 标识这是幂等响应

        HttpStatus status = HttpStatus.resolve(annotation.statusCode());
        if (status == null) {
            status = HttpStatus.OK;
        }

        return ResponseEntity.status(status).body(body);
    }
}
