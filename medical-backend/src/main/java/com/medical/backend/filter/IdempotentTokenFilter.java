package com.medical.backend.filter;

import com.medical.backend.service.IdempotentTokenService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.nio.charset.StandardCharsets;

/**
 * 一次性令牌幂等过滤器 (替代原有的状态机设计)
 * 
 * 设计原理：
 * 1. 前端事先获取Token: GET /api/idempotent/token
 * 2. 发送写请求时携带: Header X-Idempotent-Token
 * 3. 后端使用 GETDEL 原子验证并消费Token
 * 4. Token只能用一次，无状态机，简单可靠
 * 
 * 与原设计的区别：
 * - 旧设计：前端生成ReqID → Redis存PROCESSING/COMPLETED状态
 * - 新设计：后端生成Token → 前端携带 → GETDEL原子消费
 * 
 * 优势：
 * - 无状态转移，避免Redis与MySQL状态不一致
 * - Token由后端生成并签名，无法伪造
 * - GETDEL原子操作，天然保证幂等
 */
@Component
@Order(-50) // 在 TraceFilter 之后，RateLimitFilter 之前
public class IdempotentTokenFilter implements WebFilter {

    private static final Logger log = LoggerFactory.getLogger(IdempotentTokenFilter.class);

    public static final String TOKEN_HEADER = "X-Idempotent-Token";

    @Autowired
    private IdempotentTokenService idempotentTokenService;

    @Override
    @SuppressWarnings("null")
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        HttpMethod method = exchange.getRequest().getMethod();
        String path = exchange.getRequest().getPath().value();

        // 1. 只拦截写操作
        if (isReadOnlyMethod(method)) {
            return chain.filter(exchange);
        }

        // 2. 跳过不需要幂等保护的路径
        if (shouldSkipPath(path)) {
            return chain.filter(exchange);
        }

        // 3. 提取Token
        String token = exchange.getRequest().getHeaders().getFirst(TOKEN_HEADER);

        // 4. 如果没有携带Token，选择策略：
        // - 严格模式：拒绝请求
        // - 宽松模式：放行（由各接口自行决定）
        // 这里采用宽松模式，允许业务接口通过注解自行控制
        if (token == null || token.isEmpty()) {
            log.debug("请求未携带幂等Token，跳过校验: path={}", path);
            return chain.filter(exchange);
        }

        // 5. 验证并消费Token（阻塞操作，需要切换调度器）
        return Mono.fromCallable(() -> idempotentTokenService.consumeToken(token))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(valid -> {
                    if (valid) {
                        log.debug("幂等Token验证通过: path={}", path);
                        return chain.filter(exchange);
                    } else {
                        log.warn("幂等Token无效或已使用: path={}", path);
                        return rejectRequest(exchange, HttpStatus.CONFLICT,
                                "请勿重复提交，请刷新页面后重试");
                    }
                });
    }

    /**
     * 判断是否是只读方法
     */
    private boolean isReadOnlyMethod(HttpMethod method) {
        return method == HttpMethod.GET
                || method == HttpMethod.HEAD
                || method == HttpMethod.OPTIONS
                || method == HttpMethod.TRACE;
    }

    /**
     * 判断是否跳过某些路径
     */
    private boolean shouldSkipPath(String path) {
        return path.startsWith("/api/auth/") // 登录相关
                || path.startsWith("/api/idempotent/") // 获取Token的接口本身
                || path.startsWith("/actuator/") // 健康检查
                || path.equals("/api/health"); // 健康检查
    }

    /**
     * 拒绝请求并返回JSON响应
     */
    @SuppressWarnings({ "null", "DataFlowIssue" })
    private Mono<Void> rejectRequest(ServerWebExchange exchange, HttpStatus status, String message) {
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);

        String body = String.format("{\"success\":false,\"code\":%d,\"message\":\"%s\"}",
                status.value(), message);

        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        return exchange.getResponse().writeWith(
                Mono.just(exchange.getResponse().bufferFactory().wrap(bytes)));
    }
}
