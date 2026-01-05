package com.medical.backend.filter;

import com.medical.backend.common.IdempotentContext;
import com.medical.backend.service.IdempotentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.util.context.Context;

import java.nio.charset.StandardCharsets;

/**
 * 【已废弃】幂等性 WebFilter - 使用状态机设计（PROCESSING/COMPLETED）
 * 
 * @deprecated 此设计存在Redis与MySQL状态不一致的问题。
 *             请使用 {@link IdempotentTokenFilter} 替代，采用一次性Token模式。
 * 
 *             问题分析：
 *             1. PROCESSING → COMPLETED 状态转移，Redis与MySQL无法原子同步
 *             2. 网络分区或崩溃时，状态可能永久卡在PROCESSING
 *             3. 状态机设计过于复杂，增加了维护成本
 * 
 *             新设计（IdempotentTokenFilter）优势：
 *             1. 后端生成Token，前端携带，GETDEL原子消费
 *             2. 无状态转移，一个Token只能用一次
 *             3. 简单可靠，避免状态不一致
 */
// @Component // 已禁用，使用 IdempotentTokenFilter 替代
// @Order(-50)
@Deprecated
public class IdempotentWebFilter implements WebFilter {

    private static final Logger log = LoggerFactory.getLogger(IdempotentWebFilter.class);

    @Autowired
    private IdempotentService idempotentService;

    @Override
    @SuppressWarnings("null")
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        HttpMethod method = exchange.getRequest().getMethod();
        String path = exchange.getRequest().getPath().value();

        // 1. 只拦截写操作
        if (isReadOnlyMethod(method)) {
            return chain.filter(exchange);
        }

        // 2. 跳过不需要幂等保护的路径（如登录、健康检查）
        if (shouldSkipPath(path)) {
            return chain.filter(exchange);
        }

        // 3. 提取 Header
        String requestId = exchange.getRequest().getHeaders().getFirst(IdempotentContext.REQ_ID_HEADER);
        String nonce = exchange.getRequest().getHeaders().getFirst(IdempotentContext.NONCE_HEADER);
        String timestampStr = exchange.getRequest().getHeaders().getFirst(IdempotentContext.TIMESTAMP_HEADER);

        // 4. 防重放校验（如果同时提供了 Nonce 和 Timestamp）
        if (nonce != null && timestampStr != null) {
            try {
                long timestamp = Long.parseLong(timestampStr);
                if (!idempotentService.checkNonce(nonce, timestamp)) {
                    log.warn("防重放校验失败: path={}, nonce={}", path, nonce);
                    return rejectRequest(exchange, HttpStatus.BAD_REQUEST,
                            "请求已过期或重复，请刷新后重试");
                }
            } catch (NumberFormatException e) {
                log.warn("时间戳格式错误: {}", timestampStr);
                return rejectRequest(exchange, HttpStatus.BAD_REQUEST, "时间戳格式错误");
            }
        }

        // 5. 幂等性校验（如果提供了 RequestId）
        if (requestId != null && !requestId.isEmpty()) {
            // 对 RequestId 进行 Redis 预拦截
            if (!idempotentService.tryAcquireIdempotentLock(requestId,
                    IdempotentContext.IDEMPOTENT_EXPIRE_SECONDS)) {
                log.warn("幂等校验失败，请求正在处理或已完成: path={}, reqId={}", path, requestId);
                return rejectRequest(exchange, HttpStatus.CONFLICT,
                        "请勿重复提交，请稍后查看处理结果");
            }

            // 将 RequestId 放入 Reactor Context
            return chain.filter(exchange)
                    .contextWrite(Context.of(IdempotentContext.REQ_ID_KEY, requestId))
                    .doOnSuccess(v -> {
                        // 请求成功完成，标记为已完成
                        idempotentService.markCompleted(requestId);
                    })
                    .doOnError(e -> {
                        // 请求失败，释放锁允许重试（可选策略）
                        // 注意：这里选择不释放，因为可能是业务逻辑错误，不应允许无限重试
                        log.error("请求处理异常: reqId={}, error={}", requestId, e.getMessage());
                    });
        }

        // 6. 如果没有 RequestId，也允许通过（由各接口自行决定是否需要幂等）
        // 生产环境可以选择强制要求所有写操作都携带 RequestId
        log.debug("请求未携带 X-Request-Id，跳过幂等校验: path={}", path);
        return chain.filter(exchange);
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
                || path.startsWith("/actuator/") // 健康检查
                || path.equals("/api/health"); // 健康检查
    }

    /**
     * 拒绝请求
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
