package com.medical.backend.service;

import com.medical.backend.common.IdempotentContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 幂等性服务 - 提供 Redis 分布式锁能力
 * 
 * 功能：
 * 1. 防重放（Nonce）：短期锁，防止请求被截获后原样重发
 * 2. 幂等性（ReqID）：长期锁，防止业务重复处理
 * 
 * 使用流程：
 * 1. Filter 层调用 checkNonce() 进行防重放校验
 * 2. Filter 层调用 tryAcquireIdempotentLock() 进行幂等预拦截
 * 3. 业务成功后，锁自动过期释放（或手动释放）
 * 
 * 注意：这只是"快速拦截层"，真正的兜底还是要靠数据库唯一索引！
 */
@Service
public class IdempotentService {

    private static final Logger log = LoggerFactory.getLogger(IdempotentService.class);

    @Autowired
    private StringRedisTemplate redisTemplate;

    /**
     * 检查 Nonce 是否有效（防重放）
     * 
     * @param nonce     随机数
     * @param timestamp 请求时间戳
     * @return true 表示有效（首次请求），false 表示重放攻击
     */
    public boolean checkNonce(String nonce, long timestamp) {
        // 1. 检查时间戳是否在容差范围内
        long now = System.currentTimeMillis();
        if (Math.abs(now - timestamp) > IdempotentContext.TIMESTAMP_TOLERANCE_MS) {
            log.warn("请求时间戳超出容差范围: timestamp={}, now={}, diff={}ms",
                    timestamp, now, now - timestamp);
            return false;
        }

        // 2. 使用 SETNX 检查 Nonce 是否已存在
        String key = IdempotentContext.NONCE_REDIS_PREFIX + nonce;
        try {
            Boolean success = redisTemplate.opsForValue()
                    .setIfAbsent(key, "1", IdempotentContext.NONCE_EXPIRE_SECONDS, TimeUnit.SECONDS);

            if (Boolean.TRUE.equals(success)) {
                log.debug("Nonce 校验通过: {}", nonce);
                return true;
            } else {
                log.warn("检测到重放攻击! Nonce 已存在: {}", nonce);
                return false;
            }
        } catch (Exception e) {
            // Redis 故障时，选择放行（Fail Open），依赖后续数据库兜底
            log.error("Redis 异常，Nonce 校验跳过: {}", e.getMessage());
            return true;
        }
    }

    /**
     * 尝试获取幂等锁（幂等性预拦截）
     * 
     * @param requestId     请求唯一 ID
     * @param expireSeconds 锁的过期时间
     * @return true 表示获取成功（首次请求），false 表示重复请求
     *         PROCESSING 和 COMPLETED 这俩状态
     */
    public boolean tryAcquireIdempotentLock(String requestId, long expireSeconds) {
        String key = IdempotentContext.IDEMPOTENT_REDIS_PREFIX + requestId;
        try {
            Boolean success = redisTemplate.opsForValue()
                    .setIfAbsent(key, "PROCESSING", expireSeconds, TimeUnit.SECONDS);

            if (Boolean.TRUE.equals(success)) {
                log.debug("幂等锁获取成功: {}", requestId);
                return true;
            } else {
                // 检查是否是已完成的请求
                String value = redisTemplate.opsForValue().get(key);
                if ("COMPLETED".equals(value)) {
                    log.info("请求已处理完成，直接返回: {}", requestId);
                } else {
                    log.warn("请求正在处理中，拒绝重复请求: {}", requestId);
                }
                return false;
            }
        } catch (Exception e) {
            // Redis 故障时 Fail Open
            log.error("Redis 异常，幂等锁检查跳过: {}", e.getMessage());
            return true;
        }
    }

    /**
     * 标记请求已完成
     * 
     * @param requestId 请求唯一 ID
     */
    public void markCompleted(String requestId) {
        String key = IdempotentContext.IDEMPOTENT_REDIS_PREFIX + requestId;
        try {
            // 获取当前 TTL，保持原有过期时间
            Long ttl = redisTemplate.getExpire(key, TimeUnit.SECONDS);
            if (ttl != null && ttl > 0) {
                redisTemplate.opsForValue().set(key, "COMPLETED", ttl, TimeUnit.SECONDS);
                log.debug("请求标记完成: {}, TTL: {}s", requestId, ttl);
            }
        } catch (Exception e) {
            log.error("标记请求完成失败: {}", e.getMessage());
        }
    }

    /**
     * 释放幂等锁（用于请求失败时允许重试）
     * 
     * @param requestId 请求唯一 ID
     */
    public void releaseLock(String requestId) {
        String key = IdempotentContext.IDEMPOTENT_REDIS_PREFIX + requestId;
        try {
            redisTemplate.delete(key);
            log.debug("幂等锁已释放: {}", requestId);
        } catch (Exception e) {
            log.error("释放幂等锁失败: {}", e.getMessage());
        }
    }
}
