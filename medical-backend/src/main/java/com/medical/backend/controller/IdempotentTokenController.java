package com.medical.backend.controller;

import com.medical.backend.service.IdempotentTokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.HashMap;
import java.util.Map;

/**
 * 幂等令牌控制器
 * 
 * 前端使用流程：
 * 1. 在提交表单前，先调用 GET /api/idempotent/token 获取令牌
 * 2. 将令牌存储在前端（如localStorage或组件状态）
 * 3. 提交请求时，在Header中携带 X-Idempotent-Token: {token}
 * 4. 如果需要重新提交（如网络超时），需要重新获取新令牌
 */
@RestController
@RequestMapping("/api/idempotent")
public class IdempotentTokenController {

    @Autowired
    private IdempotentTokenService idempotentTokenService;

    /**
     * 获取一次性幂等令牌
     * 
     * @return 包含token的响应
     */
    @GetMapping("/token")
    public Mono<ResponseEntity<Map<String, Object>>> getToken() {
        return Mono.fromCallable(() -> {
            String token = idempotentTokenService.generateToken();
            Map<String, Object> data = new HashMap<>();
            data.put("token", token);
            data.put("expiresIn", 300); // 5分钟，告知前端过期时间
            data.put("header", "X-Idempotent-Token"); // 告知前端使用哪个Header
            return ResponseEntity.ok(data);
        }).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 获取自定义过期时间的幂等令牌
     * 
     * @param expireSeconds 过期时间（秒），最大3600秒
     * @return 包含token的响应
     */
    @GetMapping("/token/{expireSeconds}")
    public Mono<ResponseEntity<Map<String, Object>>> getTokenWithExpire(
            @PathVariable long expireSeconds) {
        return Mono.fromCallable(() -> {
            // 限制最大过期时间为1小时
            long actualExpire = Math.min(expireSeconds, 3600);
            String token = idempotentTokenService.generateToken(actualExpire);
            Map<String, Object> data = new HashMap<>();
            data.put("token", token);
            data.put("expiresIn", actualExpire);
            data.put("header", "X-Idempotent-Token");
            return ResponseEntity.ok(data);
        }).subscribeOn(Schedulers.boundedElastic());
    }
}
