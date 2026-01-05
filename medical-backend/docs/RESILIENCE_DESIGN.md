# 熔断降级设计方案 (Resilience4j)

## 简介

本项目引入 `Resilience4j` 实现微服务架构中的熔断与降级，保障系统在依赖服务不稳定时的可用性。

主要场景：
1. **RPC 远程调用**：防止外部服务故障拖垮内部线程池。
2. **本地高风险业务**：防止数据库慢查询或复杂计算耗尽资源。

## 架构概览

```
请求 -> Controller -> Service (@CircuitBreaker) -> 
                         ├─ 正常逻辑 (RPC/DB) --> 成功/失败
                         └─ 异常比例过高? -> 开启熔断 -> 直接返回 Fallback (降级数据)
```

## 配置说明

配置文件：`src/main/resources/application.properties`

我们配置了两个熔断器实例：

1. **backendA** (用于 RPC 调用)
   - 滑动窗口：最近 10 次调用
   - 失败阈值：50% (5次失败即熔断)
   - 熔断等待：10秒 (熔断后10秒内直接降级)
   - 半开状态：允许 3 次试探请求

2. **backendB** (用于本地业务)
   - 配置同上

## 使用指南

### 1. RPC 熔断示例 (`ExternalUserService`)

```java
@Service
public class ExternalUserService {

    // name="backendA" 对应配置文件中的实例
    @CircuitBreaker(name = "backendA", fallbackMethod = "getUserFallback")
    public Mono<String> getRemoteUser(Long id) {
        // ... WebClient 调用 ...
    }

    // 降级方法：签名必须一致 + Throwable参数
    public Mono<String> getUserFallback(Long id, Throwable t) {
        return Mono.just("{\"name\": \"降级用户\"}");
    }
}
```

### 2. 本地业务熔断示例 (`LocalBusinessService`)

```java
@Service
public class LocalBusinessService {

    @CircuitBreaker(name = "backendB", fallbackMethod = "localFallback")
    public Mono<String> unstableBusiness(int successRate) {
        // ... 可能抛异常的业务逻辑 ...
    }
}
```

### 3. 高级技巧：感知下游业务降级

rpc 调用通常有两种失败：
1. **物理失败**：网络超时、HTTP 500、连接拒绝。Resilience4j 自动处理。
2. **逻辑失败**：HTTP 200，但返回 `{"code": 500, "msg": "系统繁忙"}`。

默认情况下，Case 2 不会触发熔断。如果希望下游频繁返回"繁忙"时也熔断，需要手动抛出异常：

```java
// ExternalUserService.java
webClient.get()...
    .flatMap(response -> {
        // 检查业务返回值
        if (response.contains("系统繁忙") || id == 999) {
            // 手动抛错，纳入熔断统计
            return Mono.error(new RuntimeException("下游业务繁忙"));
        }
        return Mono.just(response);
    })
```

## 测试与验证

启动项目后，访问 `ResilienceController` 提供的接口：

### 测试 RPC 熔断

**URL**: `GET /api/resilience/rpc?id={id}`

1. **正常调用**: `id=1` -> 返回真实 RPC 数据。
2. **触发失败**: `id=-1` -> 代码中模拟抛出异常。
3. **熔断演示**:
   - 连续访问 5-6 次 `id=-1`。
   - 观察控制台日志，确认 fallback 被触发。
   - 此时立即访问 `id=1` (正常ID)。
   - **预期结果**: 仍然返回 Fallback 数据 (因为熔断器已打开 OPEN)。
   - 等待 10 秒后再次访问，恢复正常 (CLOSED)。

### 测试本地业务熔断

**URL**: `GET /api/resilience/local?rate={successRate}`

1. **正常调用**: `rate=100` -> 100% 成功。
2. **触发熔断**: 
   - 连续访问 6 次 `rate=0` (100% 失败)。
   - 熔断器打开。
   - 此时访问 `rate=100`。
   - **预期结果**: 返回 "系统繁忙" (降级响应)。

## 监控

（可选）Resilience4j 支持通过 Actuator 暴露 Metrics，可对接 Prometheus + Grafana 监控熔断器状态。
