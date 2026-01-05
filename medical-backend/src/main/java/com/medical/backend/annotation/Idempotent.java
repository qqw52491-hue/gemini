package com.medical.backend.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 幂等性注解 - 标记需要幂等保护的接口
 * 
 * 使用示例：
 * 
 * @Idempotent(expireSeconds = 3600)
 *                           public Mono<Result> createOrder(...) { ... }
 * 
 *                           注意：
 *                           1. 前端必须在请求头中携带 X-Request-Id
 *                           2. 若无此 Header，则不进行幂等校验（需配合 required 参数）
 */
@Target({ ElementType.METHOD, ElementType.TYPE })
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {

    /**
     * 幂等锁的过期时间（秒）
     * 默认 24 小时，适用于大多数业务场景
     */
    long expireSeconds() default 24 * 60 * 60;

    /**
     * 是否强制要求携带 X-Request-Id
     * true: 若无 Header 则直接拒绝请求
     * false: 若无 Header 则跳过幂等校验（不推荐）
     */
    boolean required() default true;

    /**
     * 幂等 Key 的前缀，用于区分不同业务
     * 默认使用请求路径
     */
    String keyPrefix() default "";

    /**
     * 描述信息，用于日志记录
     */
    String message() default "请勿重复提交";
}
