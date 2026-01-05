package com.medical.backend.service.ratelimit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
public class RedisRateLimiter {

    @Autowired
    private StringRedisTemplate redisTemplate;

    // Lua script for Token Bucket algorithm
    // KEYS[1]: rate_limit_key
    // ARGV[1]: capacity
    // ARGV[2]: refill_rate (tokens per second)
    // ARGV[3]: create_tokens (tokens requested, usually 1)
    // ARGV[4]: current_timestamp (in seconds)
    private static final String LUA_SCRIPT = "local key = KEYS[1] " +
            "local capacity = tonumber(ARGV[1]) " +
            "local rate = tonumber(ARGV[2]) " +
            "local requested = tonumber(ARGV[3]) " +
            "local now = tonumber(ARGV[4]) " +

            "local info = redis.call('HMGET', key, 'tokens', 'last_refill') " +
            "local tokens = tonumber(info[1]) " +
            "local last_refill = tonumber(info[2]) " +

            "if not tokens then " +
            "   tokens = capacity " +
            "   last_refill = now " +
            "end " +

            "local delta = math.max(0, now - last_refill) " +
            "local refill = delta * rate " +
            "tokens = math.min(capacity, tokens + refill) " +

            "if tokens >= requested then " +
            "   tokens = tokens - requested " +
            "   redis.call('HMSET', key, 'tokens', tokens, 'last_refill', now) " +
            "   redis.call('EXPIRE', key, 60) " + // Expire key after 60s of inactivity to save space
            "   return 1 " + // Allowed
            "else " +
            "   return 0 " + // Rejected
            "end";

    public boolean isAllowed(String userId, int capacity, int refillRate) {
        String key = "rate_limit:" + userId;
        DefaultRedisScript<Long> redisScript = new DefaultRedisScript<>();
        redisScript.setScriptText(LUA_SCRIPT);
        redisScript.setResultType(Long.class);

        long now = System.currentTimeMillis() / 1000;

        try {
            Long result = redisTemplate.execute(redisScript, Collections.singletonList(key),
                    String.valueOf(capacity),
                    String.valueOf(refillRate),
                    "1", // requested tokens
                    String.valueOf(now));

            return result != null && result == 1L;
        } catch (Exception e) {
            // Fail open if Redis is down
            e.printStackTrace();
            return true;
        }
    }
}
