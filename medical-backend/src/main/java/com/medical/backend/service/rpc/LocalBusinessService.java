package com.medical.backend.service.rpc;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.concurrent.ThreadLocalRandom;

/**
 * 模拟本地业务服务的熔断降级
 * 场景：数据库慢查询、复杂计算、第三方SDK调用（非HTTP）
 */
@Service
public class LocalBusinessService {

    private static final Logger log = LoggerFactory.getLogger(LocalBusinessService.class);

    /**
     * 模拟不稳定的本地业务
     * 
     * 配置了 "backendB" 熔断器
     * 
     * @param successRate 成功率 (0-100)，用于模拟故障
     * @return 业务结果
     */
    @CircuitBreaker(name = "backendB", fallbackMethod = "localFallback")
    public Mono<String> unstableBusiness(int successRate) {
        log.info("本地业务执行中... 设定成功率: {}%", successRate);

        return Mono.defer(() -> {
            int random = ThreadLocalRandom.current().nextInt(100);
            if (random >= successRate) {
                // 模拟业务失败
                log.error("本地业务随机失败! random={}, threshold={}", random, successRate);
                return Mono.error(new RuntimeException("本地业务随机异常"));
            }
            return Mono.just("本地业务执行成功: Order-" + System.currentTimeMillis());
        });
    }

    /**
     * 降级方法
     */
    public Mono<String> localFallback(int successRate, Throwable t) {
        log.warn("本地业务熔断降级: error={}", t.getMessage());
        return Mono.just("系统繁忙，请稍后重试 (降级响应)");
    }
}
