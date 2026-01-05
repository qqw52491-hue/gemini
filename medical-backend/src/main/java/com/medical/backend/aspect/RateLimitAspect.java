package com.medical.backend.aspect;

import com.medical.backend.annotation.RateLimit;
import com.medical.backend.service.ratelimit.RedisRateLimiter;
import com.medical.backend.util.JwtUtil;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.util.Objects;
import reactor.core.publisher.Mono;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.server.ServerWebExchange;
import reactor.util.context.ContextView;

// WARNING: Spring AOP in WebFlux is tricky because ThreadLocal (RequestContextHolder) doesn't work.
// We are in a Reactive Stack. Standard AOP works on method calls, but accessing request headers 
// (for Token/User) requires retrieving ServerWebExchange from Reactor Context.
// 
// However, standard @Around aspect methods return Object, so we can wrap the returning Mono/Flux.

@Aspect
@Component
public class RateLimitAspect {

    @Autowired
    private RedisRateLimiter rateLimiter;

    @Autowired
    private JwtUtil jwtUtil;

    @Around("@annotation(com.medical.backend.annotation.RateLimit)")
    public Object checkRateLimit(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        RateLimit rateLimit = method.getAnnotation(RateLimit.class);

        String methodName = method.getDeclaringClass().getSimpleName() + "." + method.getName();

        // We need to defer execution to access Reactor Context
        return Mono.deferContextual(ctx -> {

            String username = ctx.getOrDefault("username", "anonymous");

            // 2. Check API-level Limit (Global for this endpoint)
            String apiKey = "limit:api:" + methodName;
            if (!rateLimiter.isAllowed(apiKey, rateLimit.apiCapacity(), rateLimit.apiRate())) {
                return Mono.error(new RateLimitExceededException("API rate limit exceeded"));
            }

            // 3. Check User-level Limit (if not anonymous)
            if (!"anonymous".equals(username)) {
                String userKey = "limit:user:" + username + ":" + methodName;
                if (!rateLimiter.isAllowed(userKey, rateLimit.userCapacity(), rateLimit.userRate())) {
                    return Mono.error(new RateLimitExceededException("User rate limit exceeded"));
                }
            }

            // 4. Proceed
            try {
                Object result = joinPoint.proceed();
                if (result instanceof Mono) {
                    return (Mono<?>) result;
                } else {
                    // Start of non-reactive return (unlikely in WebFlux controller but possible)
                    return Mono.justOrEmpty(result);
                }
            } catch (Throwable e) {
                return Mono.error(e);
            }
        });
    }

    public static class RateLimitExceededException extends RuntimeException {
        public RateLimitExceededException(String message) {
            super(message);
        }
    }
}
