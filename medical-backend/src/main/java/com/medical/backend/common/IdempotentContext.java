package com.medical.backend.common;

/**
 * 幂等性上下文 - 用于在 Reactor Context 中传递请求唯一标识
 * 
 * 配合 IdempotentWebFilter 使用：
 * 1. Filter 从 Header 提取 ReqID/Nonce/Timestamp
 * 2. 将这些信息放入 Reactor Context
 * 3. Service/Mapper 层可通过 Mono.deferContextual() 获取
 */
public class IdempotentContext {

    // HTTP Header 名称
    public static final String REQ_ID_HEADER = "X-Request-Id"; // 业务幂等 ID
    public static final String NONCE_HEADER = "X-Nonce"; // 防重放随机数
    public static final String TIMESTAMP_HEADER = "X-Timestamp"; // 请求时间戳（毫秒）
    public static final String SIGNATURE_HEADER = "X-Signature"; // 可选：请求签名

    // Reactor Context Key
    public static final String REQ_ID_KEY = "requestId";
    public static final String NONCE_KEY = "nonce";
    public static final String TIMESTAMP_KEY = "timestamp";

    // Redis Key 前缀
    public static final String NONCE_REDIS_PREFIX = "nonce:"; // 防重放 nonce 锁
    public static final String IDEMPOTENT_REDIS_PREFIX = "idem:"; // 幂等性 reqId 锁

    // 配置常量
    public static final long TIMESTAMP_TOLERANCE_MS = 5 * 60 * 1000; // 时间戳容差：5分钟
    public static final long NONCE_EXPIRE_SECONDS = 5 * 60; // Nonce 过期时间：5分钟
    public static final long IDEMPOTENT_EXPIRE_SECONDS = 24 * 60 * 60; // 幂等锁过期：24小时

    private IdempotentContext() {
        // Utility class
    }
}
