# 幂等性设计方案 v2.0 - 一次性令牌模式

## 设计演进

### v1.0 问题（已废弃）

旧设计使用 Redis 状态机（PROCESSING → COMPLETED）：

```
问题：
1. Redis 与 MySQL 状态无法原子同步
2. 网络分区/崩溃时，状态可能永久卡在 PROCESSING
3. 前端生成 ReqID，存在伪造风险
4. 状态机设计过于复杂
```

### v2.0 新设计：一次性令牌 (One-Time Token)

```
核心原则：
1. Token 由后端生成并签名，无法伪造
2. GETDEL 原子操作，天然保证幂等
3. 无状态转移，一个 Token 只能用一次
4. 简单可靠，避免状态不一致
```

---

## 架构概览

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                              前端 (Vue.js)                                   │
├─────────────────────────────────────────────────────────────────────────────┤
│  第一层：UI 防抖                                                              │
│  ├── useSubmitGuard Hook：按钮点击后置灰，防止手抖                            │
│  └── pendingRequests Map：相同请求去重                                        │
├─────────────────────────────────────────────────────────────────────────────┤
│  提交前获取 Token                                                            │
│  GET /api/idempotent/token → { token, expiresIn, header }                   │
├─────────────────────────────────────────────────────────────────────────────┤
│  发送写请求                                                                   │
│  POST /api/xxx   Header: X-Idempotent-Token: {token}                        │
└─────────────────────────────────────────────────────────────────────────────┘
                                    │
                                    ▼
┌─────────────────────────────────────────────────────────────────────────────┐
│                             后端 (Spring WebFlux)                            │
├─────────────────────────────────────────────────────────────────────────────┤
│  第二层：IdempotentTokenFilter                                               │
│  Order: Trace(-100) → Idempotent(-50) → RateLimit(-10) → Auth(0)            │
│                                                                              │
│  处理流程（从快到慢）：                                                        │
│  1. 格式检查：字符串分割，纳秒级                                                │
│  2. 时间戳检查：数值比较，纳秒级 ⚡ 快速拒绝过期Token                            │
│  3. 签名验证：HMAC计算，微秒级                                                  │
│  4. Redis GETDEL：网络往返，毫秒级 → 存在则删除并放行，不存在则拒绝              │
├─────────────────────────────────────────────────────────────────────────────┤
│  第三层：数据库兜底                                                           │
│  ├── 流水表 Unique Index (request_id)                                        │
│  ├── 状态机 WHERE status = 'INIT'                                            │
│  └── 乐观锁 WHERE version = ?                                                │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## 文件清单

### 后端（新设计）

| 文件 | 说明 |
|------|------|
| `annotation/IdempotentToken.java` | @IdempotentToken 注解（Token前置校验） |
| `annotation/IdempotentDB.java` | @IdempotentDB 注解（数据库异常兜底） |
| `aspect/IdempotentTokenAspect.java` | Token注解切面 |
| `aspect/IdempotentDBAspect.java` | 数据库异常切面（捕获唯一键冲突） |
| `service/IdempotentTokenService.java` | 一次性令牌生成/验证/消费 |
| `controller/IdempotentTokenController.java` | 令牌获取 API |
| `filter/IdempotentTokenFilter.java` | WebFilter 全局拦截器（可选） |
| `config/GlobalExceptionHandler.java` | 全局异常处理器 |

### 后端（已废弃）

| 文件 | 说明 |
|------|------|
| `annotation/Idempotent.java` | 旧注解，保留供参考 |
| `service/IdempotentService.java` | 旧状态机实现，保留供参考 |
| `filter/IdempotentWebFilter.java` | 旧 Filter，已禁用 |

---

## 使用示例

### 前端：获取 Token 并提交

```typescript
// utils/idempotent.ts
import http from '@/utils/http'

/**
 * 获取幂等令牌
 */
export async function getIdempotentToken(): Promise<string> {
  const res = await http.get('/api/idempotent/token')
  return res.data.token
}

/**
 * 带幂等保护的提交
 */
export async function submitWithIdempotent<T>(
  submitFn: (token: string) => Promise<T>
): Promise<T> {
  const token = await getIdempotentToken()
  return submitFn(token)
}
```

```vue
<script setup lang="ts">
import { ref } from 'vue'
import http from '@/utils/http'
import { getIdempotentToken } from '@/utils/idempotent'

const isSubmitting = ref(false)

async function handleCreatePost() {
  if (isSubmitting.value) return
  
  isSubmitting.value = true
  try {
    // 1. 先获取幂等令牌
    const token = await getIdempotentToken()
    
    // 2. 携带令牌提交
    await http.post('/api/forum/posts', {
      title: '标题',
      content: '内容'
    }, {
      headers: {
        'X-Idempotent-Token': token
      }
    })
    
    alert('提交成功')
  } catch (error: any) {
    if (error.response?.status === 409) {
      alert('请勿重复提交')
    }
  } finally {
    isSubmitting.value = false
  }
}
</script>

<template>
  <button @click="handleCreatePost" :disabled="isSubmitting">
    {{ isSubmitting ? '提交中...' : '发布帖子' }}
  </button>
</template>
```

### 后端：使用 @IdempotentToken 注解

```java
import com.medical.backend.annotation.IdempotentToken;

// 方式1：强制要求幂等Token（默认）
@IdempotentToken
@PostMapping("/orders")
public Mono<ResponseEntity<?>> createOrder(@RequestBody OrderDTO dto) {
    // 幂等性由 @IdempotentToken 注解自动处理
    // 如果Token无效或已使用，会自动返回 409 Conflict
    return orderService.createOrder(dto)
        .map(order -> ResponseEntity.ok(order));
}

// 方式2：可选幂等Token（不携带也放行）
@IdempotentToken(required = false)
@PostMapping("/comments")
public Mono<ResponseEntity<?>> addComment(@RequestBody CommentDTO dto) {
    return commentService.addComment(dto)
        .map(comment -> ResponseEntity.ok(comment));
}

// 方式3：自定义错误消息
@IdempotentToken(
    message = "订单已提交，请勿重复操作",
    missingTokenMessage = "请先获取订单令牌"
)
@PostMapping("/payment")
public Mono<ResponseEntity<?>> pay(@RequestBody PaymentDTO dto) {
    return paymentService.pay(dto)
        .map(result -> ResponseEntity.ok(result));
}

// 方式4：类级别注解（整个Controller的所有方法都需要幂等Token）
@IdempotentToken
@RestController
@RequestMapping("/api/sensitive")
public class SensitiveController {
    // 所有方法都自动应用幂等校验
}
```

### 注解 vs Filter：如何选择？

| 方式 | 适用场景 | 粒度 |
|------|---------|------|
| `@IdempotentToken` 注解 | 只需要部分接口幂等保护 | 方法/类级别 |
| `IdempotentTokenFilter` | 所有写接口都需要幂等保护 | 全局 |

**建议**：使用注解方式，更灵活，按需配置

---

### 后端：使用 @IdempotentDB 注解（数据库兜底）

当业务执行后，数据库抛出唯一键冲突异常时，自动捕获并返回"已处理"响应。

**前置条件**：数据库表必须有唯一索引

```sql
-- 订单表：订单号唯一
CREATE UNIQUE INDEX uk_order_no ON orders(order_no);

-- 支付表：支付ID唯一
CREATE UNIQUE INDEX uk_payment_id ON payments(payment_id);
```

**使用示例**：

```java
import com.medical.backend.annotation.IdempotentDB;

// 基础用法：捕获唯一键冲突，返回友好提示
@IdempotentDB
@PostMapping("/orders")
public Mono<ResponseEntity<?>> createOrder(@RequestBody OrderDTO dto) {
    // 业务正常执行，如果 order_no 已存在，会抛出 DuplicateKeyException
    // @IdempotentDB 会自动捕获，返回 { success: true, message: "请求已处理..." }
    return orderService.createOrder(dto);
}

// 自定义消息和状态码
@IdempotentDB(
    message = "订单已创建，请勿重复提交",
    statusCode = 200  // 返回200表示"幂等成功"，而不是报错
)
@PostMapping("/payment/callback")
public Mono<ResponseEntity<?>> paymentCallback(@RequestBody PaymentNotify notify) {
    return paymentService.handleCallback(notify);
}
```

**响应示例**：

```json
// 首次请求 - 正常处理
{
  "success": true,
  "data": { "orderId": 12345, "status": "created" }
}

// 重复请求 - 幂等响应（由 @IdempotentDB 自动处理）
{
  "success": true,
  "code": 200,
  "message": "请求已处理，请勿重复提交",
  "idempotent": true
}
```

---

### 两种注解对比

| 注解 | 检查时机 | 原理 | 适用场景 |
|------|---------|------|---------|
| `@IdempotentToken` | 业务执行**前** | Token前置校验 | 需要用户主动获取Token |
| `@IdempotentDB` | 业务执行**后** | 捕获SQL唯一键异常 | 依赖数据库唯一索引 |

**最佳实践**：两者可以组合使用！

```java
@IdempotentToken           // 第一层：Token前置拦截（减少数据库压力）
@IdempotentDB              // 第二层：数据库兜底（最终保障）
@PostMapping("/orders")
public Mono<ResponseEntity<?>> createOrder(@RequestBody OrderDTO dto) {
    return orderService.createOrder(dto);
}
```

---

## Token 设计

### Token 格式

```
{randomId}.{timestamp}.{signature}

示例：
abc123XYZ456.1704067200000.hmac_signature_base64
```

### 组成部分

| 部分 | 说明 |
|------|------|
| `randomId` | 16 字节随机数的 Base64 编码 |
| `timestamp` | 生成时间戳（毫秒） |
| `signature` | HMAC-SHA256 签名，防止伪造 |

### 安全保障

1. **签名验证**：使用服务端密钥签名，客户端无法伪造
2. **时效性**：Token 有过期时间（默认 5 分钟）
3. **一次性**：GETDEL 原子操作，用过即删

---

## Redis Key 规范

| Key 模式 | TTL | 说明 |
|----------|-----|------|
| `idem:token:{token}` | 5 分钟（可配置） | 一次性幂等令牌 |

---

## API 规范

### 获取令牌

```
GET /api/idempotent/token

Response:
{
  "token": "abc123.1704067200000.signature",
  "expiresIn": 300,
  "header": "X-Idempotent-Token"
}
```

### 获取自定义过期时间的令牌

```
GET /api/idempotent/token/{expireSeconds}

Response:
{
  "token": "abc123.1704067200000.signature",
  "expiresIn": 600,  // 实际过期时间，最大3600秒
  "header": "X-Idempotent-Token"
}
```

---

## 错误码

| HTTP Status | 说明 |
|-------------|------|
| 409 Conflict | 幂等冲突（Token 无效、已过期或已使用） |

---

## 配置项

```yaml
# application.yml
idempotent:
  token:
    secret: your-secret-key-change-in-production  # Token 签名密钥
```

---

## 防重放 vs 幂等性：为什么不需要单独的 Nonce？

### 旧设计（v1.0）的两层机制

```
1. 防重放层：Nonce + Timestamp
   - 前端生成随机 Nonce，携带当前时间戳
   - 后端验证时间戳在5分钟内，且 Nonce 未使用过
   - 目的：防止请求被中间人截获后原样重放

2. 幂等性层：RequestId + 状态机
   - 前端生成业务 ID（如订单号）
   - 后端用状态机 PROCESSING → COMPLETED
   - 目的：防止业务重复处理
```

### 新设计（v2.0）的统一方案

**一次性 Token 天然同时解决了防重放和幂等性：**

| 特性 | 如何防重放 | 如何保证幂等 |
|------|-----------|-------------|
| **一次性消费** | 即使请求被截获重放，Token已删除，自动拒绝 | Token只能用一次，业务只处理一次 |
| **过期时间** | 默认5分钟过期，相当于内置Timestamp校验 | 过期Token无效 |
| **签名验证** | HMAC签名，无法伪造Token | 无法伪造有效Token |
| **后端生成** | 攻击者无法预生成Token | 每次提交需要新Token |

### 结论

```
✅ 不再需要单独的 Nonce + Timestamp 机制
✅ 一次性 Token 已涵盖防重放功能
✅ 代码更简洁，逻辑更清晰
```

### 保留的旧代码（可选使用）

如果你有特殊场景需要单独的防重放（如某些不需要幂等但需要防重放的场景），
`IdempotentService.checkNonce()` 方法仍然保留可用：

```java
// 单独的防重放校验（可选）
@Autowired
private IdempotentService idempotentService;

public boolean validateRequest(String nonce, long timestamp) {
    return idempotentService.checkNonce(nonce, timestamp);
}
```

---

## 设计原则

1. **Fail Close**：Redis 故障时拒绝请求（幂等是核心需求）
2. **只拦截写操作**：GET/HEAD/OPTIONS/TRACE 直接通过
3. **跳过特定接口**：
   - `/api/auth/*` 认证接口
   - `/api/idempotent/*` 令牌获取接口
   - `/actuator/*` 健康检查

---

## 对比：新旧设计

| 维度 | v1.0 状态机 | v2.0 一次性令牌 |
|------|-------------|-----------------|
| Token 来源 | 前端生成 | 后端生成 |
| 状态管理 | PROCESSING → COMPLETED | 无状态 |
| 原子性 | SETNX + SET (两步) | GETDEL (一步) |
| 伪造风险 | 有 | 无（签名验证） |
| 一致性 | 可能不一致 | 天然一致 |
| 复杂度 | 高 | 低 |
| Redis 故障策略 | Fail Open | Fail Close |
