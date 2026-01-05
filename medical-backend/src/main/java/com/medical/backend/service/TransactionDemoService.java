package com.medical.backend.service;

import com.medical.backend.entity.LocalMessage;
import com.medical.backend.entity.Orders;
import com.medical.backend.mapper.LocalMessageMapper;
import com.medical.backend.mapper.OrdersMapper;
import com.medical.backend.mapper.WalletMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;

import java.math.BigDecimal;

@Service
public class TransactionDemoService {

    @Autowired
    private WalletMapper walletMapper;

    @Autowired
    private LocalMessageMapper localMessageMapper;

    @Autowired
    private OrdersMapper ordersMapper;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private PlatformTransactionManager transactionManager;

    /**
     * Deducts balance and schedules a message in the SAME local transaction.
     */
    @Transactional
    public void deductAndSchedule(Long userId, BigDecimal amount, String traceId) {
        // 1. Local Business Logic: Deduct Balance
        int updated = walletMapper.decreaseBalance(userId, amount);
        if (updated == 0) {
            throw new RuntimeException("Insufficient balance or user not found");
        }

        // 2. Local Message Table: Record the intent to send message
        LocalMessage message = new LocalMessage();
        message.setContent("Balance deducted for user " + userId + ": " + amount);
        message.setStatus("PENDING");
        message.setRetryCount(0);
        message.setTraceId(traceId);

        localMessageMapper.insert(message);

        // If this method throws exception, both DB ops roll back.
        // If it returns, both are committed.
    }

    /**
     * Create an order in INIT state (0).
     */
    public Orders createOrder(Long userId, BigDecimal amount) {
        Orders order = new Orders();
        order.setUserId(userId);
        order.setAmount(amount);
        order.setStatus(0); // INIT
        ordersMapper.insert(order);
        return order;
    }

    /**
     * Pay for the order:
     * 1. Advance Order State: 0 (Init) -> 1 (Processing/Paid)
     * 2. Insert Local Message (to trigger fulfillment)
     * All in one transaction.
     */
    @Transactional
    public void payOrder(Long orderId, String traceId) {
        // 1. Check and Update Order (Optimistic Locking)
        // Try to update status from 0 to 1
        int rows = ordersMapper.updateStatus(orderId, 1, 0);
        if (rows == 0) {
            throw new RuntimeException("Order not in payable state (status must be 0) or not found.");
        }

        // Fetch order details for message
        Orders order = ordersMapper.selectById(orderId);

        // 2. Insert Local Message
        LocalMessage message = new LocalMessage();
        // The content could be JSON, here simple text for demo
        message.setContent("ORDER_PAYMENT_SUCCESS:" + orderId + ":" + order.getAmount());
        message.setStatus("PENDING");
        message.setRetryCount(0);
        message.setTraceId(traceId);

        localMessageMapper.insert(message);

        // 3. Register a hook to trigger execution IMMEDIATELY after transaction commit
        // This is better than waiting for the 5s schedule.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                eventPublisher.publishEvent(new LocalMessageCreatedEvent(message));
            }
        });
    }

    // Simple Event Class
    public static class LocalMessageCreatedEvent {
        private final LocalMessage message;

        public LocalMessageCreatedEvent(LocalMessage message) {
            this.message = message;
        }

        public LocalMessage getMessage() {
            return message;
        }
    }

    /**
     * ATOMICALLY update the Order Status (Business) and Message Status (Infra).
     * This is the "Local Transaction" on the consumer side.
     */
    @Transactional
    public void completeOrderAndMessage(Long orderId, Long messageId) {
        // 1. Update Business State
        // Advance Order 1 (Processing) -> 2 (Completed)
        ordersMapper.updateStatus(orderId, 2, 1);

        // 2. Acknowledge Message
        // Mark as PROCESSED
        // Note: passing retryCount is optional here if we just want to mark success,
        // but for safety we can just set it.
        // In a real app we might fetch the msg first to get current retry count,
        // or just accept we are overwriting it.
        localMessageMapper.updateStatus(messageId, "PROCESSED", 0);
    }

    /**
     * 手动控制事务示例 (Manual Transaction Control)
     * 不使用 @Transactional 注解，而是使用 PlatformTransactionManager 显式开启、提交、回滚。
     */
    public String manualDeductAndOrder(Long userId, BigDecimal amount) {
        // 1. 定义事务属性 (隔离级别、传播行为等)
        DefaultTransactionDefinition def = new DefaultTransactionDefinition();
        def.setName("manual-tx-deduct-order");
        def.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);

        // 2. 开启事务，获取事务状态
        TransactionStatus status = transactionManager.getTransaction(def);

        try {
            // 3. 执行业务逻辑 (Business Logic)

            // Step A: 扣减余额
            int updated = walletMapper.decreaseBalance(userId, amount);
            if (updated == 0) {
                throw new RuntimeException("余额不足或用户未找到 (Insufficient balance or user not found)");
            }

            // Step B: 创建订单 (模拟第二步数据库操作)
            Orders order = new Orders();
            order.setUserId(userId);
            order.setAmount(amount);
            order.setStatus(1); // PAID
            ordersMapper.insert(order);

            // 模拟异常 (如果金额是 8888，则触发异常回滚)
            if (amount.compareTo(new BigDecimal("8888")) == 0) {
                throw new RuntimeException("金额非法，触发回滚演示! (Illegal amount, rollback triggered!)");
            }

            // 4. 提交事务 (Commit)
            transactionManager.commit(status);
            return "手动事务执行成功: 扣款完成，订单已创建 (ID: " + order.getId() + ")";

        } catch (Exception ex) {
            // 5. 回滚事务 (Rollback)
            transactionManager.rollback(status);
            // 继续抛出异常或返回错误信息
            throw new RuntimeException("手动事务回滚: " + ex.getMessage(), ex);
        }
    }
}
