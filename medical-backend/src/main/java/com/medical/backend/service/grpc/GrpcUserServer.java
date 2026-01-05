package com.medical.backend.service.grpc;

import com.medical.backend.grpc.lib.UserRequest;
import com.medical.backend.grpc.lib.UserResponse;
import com.medical.backend.grpc.lib.UserServiceGrpc;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * gRPC 服务端实现
 * 提供 UserService 服务
 */
@GrpcService
public class GrpcUserServer extends UserServiceGrpc.UserServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(GrpcUserServer.class);

    @Override
    public void getUser(UserRequest request, StreamObserver<UserResponse> responseObserver) {
        long id = request.getId();
        log.info("gRPC Server收到请求: id={}", id);

        // 模拟异常：id < 0
        if (id < 0) {
            responseObserver.onError(new RuntimeException("gRPC服务端异常: ID无效"));
            return;
        }

        // 模拟复杂业务逻辑
        // 在这里，我们可以查询数据库等
        UserResponse response = UserResponse.newBuilder()
                .setId(id)
                .setName("gRPC User " + id)
                .setEmail("user" + id + "@grpc.com")
                .build();

        // 发送响应
        responseObserver.onNext(response);
        // 结束会话
        responseObserver.onCompleted();
    }
}
