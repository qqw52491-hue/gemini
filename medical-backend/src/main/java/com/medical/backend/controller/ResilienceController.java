package com.medical.backend.controller;

import com.medical.backend.service.rpc.ExternalUserService;
import com.medical.backend.service.rpc.LocalBusinessService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.Map;

/**
 * 熔断降级演示控制器
 */
@RestController
@RequestMapping("/api/resilience")
public class ResilienceController {

    @Autowired
    private ExternalUserService externalUserService;

    @Autowired
    private LocalBusinessService localBusinessService;

    /**
     * 1. 模拟 RPC 调用 (Resilience4j backendA)
     * 
     * 测试方法：
     * - 正常：/api/resilience/rpc?id=1
     * - 异常：/api/resilience/rpc?id=-1 (立即触发Fallback)
     * - 超时：/api/resilience/rpc?id=1&delay=5000
     * (配合配置的TimeLimiter使用，当前配置仅CircuitBreaker)
     * 
     * 熔断测试：
     * 连续多次调用 id=-1，触发 backendA 熔断。
     * 熔断后，即使调用 id=1 (正常ID)，也会直接返回 Fallback 结果，而不发起网络请求。
     */
    @GetMapping("/rpc")
    public Mono<ResponseEntity<Map<String, Object>>> testRpc(
            @RequestParam(defaultValue = "1") Long id,
            @RequestParam(defaultValue = "0") long delay) {

        return externalUserService.getRemoteUser(id, delay)
                .map(result -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("success", true);
                    map.put("data", result);
                    map.put("source", result.contains("Fallback") ? "FALLBACK" : "RPC");
                    return ResponseEntity.ok(map);
                });
    }

    /**
     * 2. 模拟本地业务熔断 (Resilience4j backendB)
     * 
     * 测试方法：
     * - /api/resilience/local?rate=100 (100%成功)
     * - /api/resilience/local?rate=0 (100%失败，触发Fallback)
     * 
     * 熔断测试：
     * 连续多次 rate=0，导致 backendB 熔断。
     * 熔断后，调用 rate=100 也会返回 "系统繁忙"。
     */
    @GetMapping("/local")
    public Mono<ResponseEntity<Map<String, Object>>> testLocal(
            @RequestParam(defaultValue = "80") int rate) {

        return localBusinessService.unstableBusiness(rate)
                .map(result -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("success", true);
                    map.put("data", result);
                    map.put("status", result.contains("繁忙") ? "DEGRADED" : "NORMAL");
                    return ResponseEntity.ok(map);
                });
    }

    @Autowired
    private com.medical.backend.service.grpc.GrpcUserService grpcUserService;

    /**
     * 3. 模拟 gRPC 调用 (Resilience4j backendA)
     * 
     * 测试方法：
     * - 正常：/api/resilience/grpc?id=1
     * - 异常：/api/resilience/grpc?id=-1 (触发服务端异常 -> 熔断)
     */
    @GetMapping("/grpc")
    public Mono<ResponseEntity<Map<String, Object>>> testGrpc(@RequestParam(defaultValue = "1") Long id) {
        return grpcUserService.getGrpcUser(id)
                .map(result -> {
                    Map<String, Object> map = new HashMap<>();
                    map.put("success", true);
                    map.put("data", result);
                    return ResponseEntity.ok(map);
                });
    }
}
