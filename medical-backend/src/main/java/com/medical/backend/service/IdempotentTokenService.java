package com.medical.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

/**
 * 一次性幂等令牌服务 (One-Time Token)
 * 
 * 设计原则：
 * 1. 简单可靠：无状态机，一个Token只能用一次
 * 2. 原子操作：使用 Redis GETDEL 保证原子性
 * 3. 安全性：Token加密签名，防止伪造
 * 
 * 使用流程：
 * 1. 前端调用 GET /api/idempotent/token 获取Token
 * 2. 前端发写请求时携带 Header: X-Idempotent-Token: {token}
 * 3. 后端验证Token并原子删除，验证通过则处理请求
 * 
 * 优势：
 * - 无 PROCESSING/COMPLETED 状态，避免 Redis/MySQL 状态不一致
 * - Token自带签名，无需额外查询即可验证基本格式
 * - GETDEL 原子操作，天然幂等
 */
@Service
public class IdempotentTokenService {

    private static final Logger log = LoggerFactory.getLogger(IdempotentTokenService.class);

    private static final String TOKEN_REDIS_PREFIX = "idem:token:";
    private static final long DEFAULT_EXPIRE_SECONDS = 5 * 60; // 默认5分钟过期
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    // 时间戳容差：比Redis TTL稍大一点，允许一定的时钟偏差
    // 这个检查是"快速拒绝"，真正的过期由Redis TTL保证
    private static final long TIMESTAMP_TOLERANCE_MS = 10 * 60 * 1000; // 10分钟

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Value("${idempotent.token.secret:default-secret-change-in-production}")
    private String tokenSecret;

    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * 生成一次性幂等令牌
     * 
     * Token格式: {randomId}.{timestamp}.{signature}
     * - randomId: 16字节随机数的Base64编码
     * - timestamp: 生成时间戳
     * - signature: HMAC签名，防止伪造
     * 
     * @return 加密的幂等令牌
     */
    public String generateToken() {
        return generateToken(DEFAULT_EXPIRE_SECONDS);
    }

    /**
     * 生成一次性幂等令牌（自定义过期时间）
     * 
     * @param expireSeconds 过期时间（秒）
     * @return 加密的幂等令牌
     */
    public String generateToken(long expireSeconds) {
        // 1. 生成随机ID
        byte[] randomBytes = new byte[16];
        secureRandom.nextBytes(randomBytes);
        String randomId = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        // 2. 当前时间戳
        long timestamp = System.currentTimeMillis();

        // 3. 计算HMAC签名
        String payload = randomId + "." + timestamp;
        String signature = hmacSign(payload);

        // 4. 组装Token
        String token = payload + "." + signature;

        // 5. 存入Redis（值存1表示有效，内容不重要，重要的是key存在）
        String redisKey = TOKEN_REDIS_PREFIX + token;
        try {
            redisTemplate.opsForValue().set(redisKey, "1", expireSeconds, TimeUnit.SECONDS);
            log.debug("生成幂等Token成功: {}", token.substring(0, 20) + "...");
        } catch (Exception e) {
            log.error("存储幂等Token到Redis失败: {}", e.getMessage());
            throw new RuntimeException("生成幂等Token失败，请稍后重试");
        }

        return token;
    }

    /**
     * 消费一次性令牌（验证并删除）
     * 
     * 使用 GETDEL 原子操作：
     * - 如果Token存在 → 删除并返回true（首次请求，允许处理）
     * - 如果Token不存在 → 返回false（重复请求或无效Token）
     * 
     * @param token 幂等令牌
     * @return true表示验证通过（首次使用），false表示无效或已使用
     */
    public boolean consumeToken(String token) {
        if (token == null || token.isEmpty()) {
            log.warn("幂等Token为空");
            return false;
        }

        // 1. 先验证Token格式和签名（快速失败，减少Redis压力）
        if (!verifyTokenFormat(token)) {
            log.warn("幂等Token格式或签名无效: {}", maskToken(token));
            return false;
        }

        // 2. 原子操作：获取并删除
        String redisKey = TOKEN_REDIS_PREFIX + token;
        try {
            // GETDEL: Redis 6.2+ 支持，原子获取并删除
            // 如果Redis版本较低，可以用Lua脚本实现
            String value = redisTemplate.opsForValue().getAndDelete(redisKey);

            if (value != null) {
                log.debug("幂等Token消费成功: {}", maskToken(token));
                return true;
            } else {
                log.warn("幂等Token不存在或已使用: {}", maskToken(token));
                return false;
            }
        } catch (Exception e) {
            // Redis故障时的策略选择：
            // - Fail Open（放行）：高可用但牺牲幂等保障
            // - Fail Close（拒绝）：严格保障但可能影响可用性
            // 这里选择 Fail Close，因为幂等是核心需求
            log.error("Redis异常，拒绝请求: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 验证Token格式、时间戳和签名
     * 
     * 校验顺序（从快到慢）：
     * 1. 格式检查：字符串分割，纳秒级
     * 2. 时间戳检查：数值比较，纳秒级 ⚡ 快速拒绝过期Token
     * 3. 签名验证：HMAC计算，微秒级
     * 
     * 时间戳检查可以在不触发Redis的情况下拒绝大量过期/伪造请求
     */
    private boolean verifyTokenFormat(String token) {
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            log.debug("Token格式错误: 不是3段");
            return false;
        }

        String randomId = parts[0];
        String timestampStr = parts[1];
        String signature = parts[2];

        // 1. 验证时间戳格式并快速校验有效期
        long timestamp;
        try {
            timestamp = Long.parseLong(timestampStr);
        } catch (NumberFormatException e) {
            log.debug("Token时间戳格式错误: {}", timestampStr);
            return false;
        }

        // 2. 快速时间戳校验：拒绝明显过期的Token，避免Redis调用
        long now = System.currentTimeMillis();
        long age = now - timestamp;
        if (age < 0 || age > TIMESTAMP_TOLERANCE_MS) {
            log.debug("Token时间戳超出容差范围: age={}ms, tolerance={}ms", age, TIMESTAMP_TOLERANCE_MS);
            return false;
        }

        // 3. 验证签名
        String payload = randomId + "." + timestampStr;
        String expectedSignature = hmacSign(payload);
        if (!signature.equals(expectedSignature)) {
            log.debug("Token签名验证失败");
            return false;
        }

        return true;
    }

    /**
     * HMAC签名
     */
    private String hmacSign(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            SecretKeySpec secretKeySpec = new SecretKeySpec(
                    tokenSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM);
            mac.init(secretKeySpec);
            byte[] hmacBytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hmacBytes);
        } catch (Exception e) {
            throw new RuntimeException("HMAC签名失败", e);
        }
    }

    /**
     * 脱敏Token用于日志
     */
    private String maskToken(String token) {
        if (token == null || token.length() <= 10) {
            return "***";
        }
        return token.substring(0, 10) + "...";
    }
}
