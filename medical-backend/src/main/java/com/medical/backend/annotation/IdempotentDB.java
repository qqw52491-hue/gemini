package com.medical.backend.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 数据库幂等注解 - 基于数据库唯一约束的幂等保障
 * 
 * 工作原理：
 * 1. 业务方法正常执行（插入数据库，依赖唯一索引）
 * 2. 如果发生唯一键冲突（DuplicateKeyException），捕获异常
 * 3. 返回"已处理"响应，而不是抛出错误
 * 
 * 使用场景：
 * - 订单创建：order_no 唯一索引
 * - 支付回调：payment_id 唯一索引
 * - 用户注册：username/email 唯一索引
 * 
 * 使用示例：
 * 
 * <pre>
 * // 基础用法：捕获唯一键冲突，返回友好提示
 * &#64;IdempotentDB
 * &#64;PostMapping("/orders")
 * public Mono<ResponseEntity<?>> createOrder(@RequestBody OrderDTO dto) {
 *     return orderService.createOrder(dto); // 依赖数据库 order_no 唯一索引
 * }
 * 
 * // 高级用法：捕获异常后查询已有记录返回
 * @IdempotentDB(queryExisting = true, existingQueryMethod = "findByOrderNo")
 * &#64;PostMapping("/orders")
 * public Mono<ResponseEntity<?>> createOrder(@RequestBody OrderDTO dto) {
 *     return orderService.createOrder(dto);
 * }
 * </pre>
 * 
 * 前置条件：
 * 数据库表必须有唯一索引，例如：
 * CREATE UNIQUE INDEX uk_order_no ON orders(order_no);
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface IdempotentDB {

    /**
     * 幂等冲突时返回的消息
     */
    String message() default "请求已处理，请勿重复提交";

    /**
     * 是否尝试查询已存在的记录并返回
     * 
     * true: 发生冲突时，调用 existingQueryMethod 查询已有记录
     * false: 直接返回 message 消息
     */
    boolean queryExisting() default false;

    /**
     * 查询已存在记录的方法名（在同一个 Service 中）
     * 
     * 只有 queryExisting=true 时生效
     * 方法签名示例：Mono<Order> findByOrderNo(String orderNo)
     */
    String existingQueryMethod() default "";

    /**
     * 从请求中提取幂等Key的参数名
     * 
     * 例如：idField = "orderNo" 表示从方法参数或DTO中提取 orderNo 字段
     * 用于 queryExisting=true 时查询已有记录
     */
    String idField() default "";

    /**
     * HTTP 状态码
     * 
     * 发生幂等冲突时返回的状态码
     * 200: 表示"请求成功，返回已有结果"（幂等语义）
     * 409: 表示"冲突"（传统语义）
     */
    int statusCode() default 200;
}
