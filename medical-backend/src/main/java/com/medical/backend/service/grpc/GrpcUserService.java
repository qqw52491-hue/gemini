package com.medical.backend.service.grpc;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.medical.backend.grpc.lib.UserRequest;
import com.medical.backend.grpc.lib.UserResponse;
import com.medical.backend.grpc.lib.UserServiceGrpc;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * gRPC 客户端
 * 演示 gRPC 调用 + 熔断降级
 */
@Service
public class GrpcUserService {

    private static final Logger log = LoggerFactory.getLogger(GrpcUserService.class);

    // 用于处理 gRPC 回调的线程池（简单的单个线程即可，或者用公共池）
    private final Executor grpcExecutor = Executors.newCachedThreadPool();

    @GrpcClient("local-grpc-server")
    private UserServiceGrpc.UserServiceFutureStub userStub;

    /**
     * 发起 gRPC 调用
     * 
     * 熔断配置：使用 backendA (与之前 HTTP 例子共用配置)
     */
    @CircuitBreaker(name = "backendA", fallbackMethod = "getGrpcUserFallback")
    public Mono<String> getGrpcUser(Long id) {
        log.info("gRPC invoke start: id={}", id);

        return Mono.create(sink -> {
            UserRequest request = UserRequest.newBuilder().setId(id).build();
            ListenableFuture<UserResponse> future = userStub.getUser(request);

            Futures.addCallback(future, new FutureCallback<UserResponse>() {
                @Override
                public void onSuccess(UserResponse result) {
                    // 转成 JSON 格式返回，方便前端展示
                    String json = String.format(
                            "{\"id\": %d, \"name\": \"%s\", \"email\": \"%s\", \"source\": \"gRPC\"}",
                            result.getId(), result.getName(), result.getEmail());
                    sink.success(json);
                }

                @Override
                public void onFailure(Throwable t) {
                    sink.error(t);
                }
            }, grpcExecutor);
        });
    }

    /**
     * gRPC 熔断降级
     */
    public Mono<String> getGrpcUserFallback(Long id, Throwable t) {
        log.warn("gRPC Fallback triggered: id={}, error={}", id, t.getMessage());
        String fallbackJson = String.format(
                "{\"id\": %d, \"name\": \"Fallback User\", \"source\": \"gRPC Fallback\"}",
                id);
        return Mono.just(fallbackJson);
    }
}
