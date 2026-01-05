package com.medical.backend.service.rpc;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;

/**
 * 模拟 RPC 远程服务调用
 * 使用 Resilience4j 进行熔断保护
 */
@Service
public class ExternalUserService {

    private static final Logger log = LoggerFactory.getLogger(ExternalUserService.class);
    private final WebClient webClient;

    public ExternalUserService(WebClient.Builder webClientBuilder) {
        this.webClient = webClientBuilder.baseUrl("https://jsonplaceholder.typicode.com").build();
    }

    /**
     * 模拟 RPC 调用：获取远程用户信息
     * 
     * 配置了 "backendA" 熔断器：
     * - 失败率超过 50% 开启熔断
     * - 熔断后直接走 fallback
     * 
     * @param id      用户ID
     * @param delayMs 模拟延迟（毫秒），用于手动触发超时或异常
     * @return 用户信息 JSON 字符串
     */
    @CircuitBreaker(name = "backendA", fallbackMethod = "getUserFallback")
    public Mono<String> getRemoteUser(Long id, long delayMs) {
        log.info("RPC调用开始: getUser({})", id);

        // 模拟异常：如果ID是负数，直接抛错
        if (id < 0) {
            return Mono.error(new RuntimeException("模拟RPC异常"));
        }

        return Mono.deferContextual(ctx -> {
            String traceId = ctx.getOrDefault("traceId", "");

            return webClient.get()
                    .uri("/users/{id}", id)
                    .header("X-Trace-Id", traceId) // 透传 TraceId
                    .retrieve()
                    .bodyToMono(String.class)
                    .delayElement(Duration.ofMillis(delayMs)) // 模拟网络延迟
                    .flatMap(response -> {
                        // 模拟：即便HTTP 200，如果业务内容包含错误标识，也要算作失败！
                        // 这解决了"被调用方降级了，RPC客户端不知道"的问题
                        if (id == 999) { // 假设999代表对方业务繁忙
                            return Mono.error(new RuntimeException("RPC业务失败: 对方系统繁忙"));
                        }
                        return Mono.just(response);
                    })
                    .doOnSuccess(s -> log.info("RPC调用成功"))
                    .doOnError(e -> log.error("RPC调用失败: {}", e.getMessage()));
        });
    }

    /**
     * 熔断降级方法 (Fallback)
     * 
     * 注意：
     * 1. 方法签名必须与原方法一致
     * 2. 必须多一个 Throwable 参数放在最后
     */
    public Mono<String> getUserFallback(Long id, long delayMs, Throwable t) {
        log.warn("RPC熔断降级触发: id={}, error={}", id, t.getMessage());

        // 返回兜底数据
        String fallbackJson = String.format(
                "{\"id\": %d, \"name\": \"Fallback User (降级)\", \"email\": \"fallback@example.com\", \"source\": \"Local Cache\"}",
                id);
        return Mono.just(fallbackJson);
    }
}
