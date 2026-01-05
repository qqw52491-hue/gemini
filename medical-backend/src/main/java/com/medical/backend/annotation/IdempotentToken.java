package com.medical.backend.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 幂等令牌注解 - 标记需要幂等保护的接口
 * 
 * 使用示例：
 * 
 * <pre>
 * // 必须携带幂等Token
 * &#64;IdempotentToken
 * &#64;PostMapping("/orders")
 * public Mono<ResponseEntity<?>> createOrder(...) { ... }
 * 
 * // 可选幂等Token（不携带也放行，但携带了就必须有效）
 * &#64;IdempotentToken(required = false)
 * &#64;PostMapping("/comments")
 * public Mono<ResponseEntity<?>> addComment(...) { ... }
 * 
 * // 自定义错误消息
 * @IdempotentToken(message = "订单已提交，请勿重复操作")
 * &#64;PostMapping("/payment")
 * public Mono<ResponseEntity<?>> pay(...) { ... }
 * </pre>
 * 
 * 前端使用流程：
 * 1. 先调用 GET /api/idempotent/token 获取一次性令牌
 * 2. 在请求头携带 X-Idempotent-Token: {token}
 * 3. 令牌只能使用一次，重复使用会返回 409 Conflict
 */
@Target({ ElementType.METHOD, ElementType.TYPE })
@Retention(RetentionPolicy.RUNTIME)
public @interface IdempotentToken {

    /**
     * 是否强制要求携带幂等Token
     * 
     * true（默认）: 不携带Token则直接拒绝请求，返回 400 Bad Request
     * false: 不携带Token则跳过幂等校验（不推荐生产环境使用）
     */
    boolean required() default true;

    /**
     * 幂等冲突时的错误消息
     * 
     * 当Token无效、已过期或已使用时，返回此消息
     */
    String message() default "请勿重复提交，请刷新页面后重试";

    /**
     * 缺少Token时的错误消息
     * 
     * 当 required=true 但请求未携带Token时，返回此消息
     */
    String missingTokenMessage() default "缺少幂等令牌，请先获取令牌后再提交";

    /**
     * 请求头名称
     * 
     * 默认使用 X-Idempotent-Token，一般不需要修改
     */
    String headerName() default "X-Idempotent-Token";
}
