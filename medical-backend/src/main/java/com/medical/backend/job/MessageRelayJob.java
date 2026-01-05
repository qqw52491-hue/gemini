package com.medical.backend.job;

import com.medical.backend.entity.LocalMessage;
import com.medical.backend.entity.RemoteOpLog;
import com.medical.backend.mapper.LocalMessageMapper;
import com.medical.backend.mapper.RemoteOpLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import com.medical.backend.mapper.OrdersMapper;

import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import com.medical.backend.service.TransactionDemoService.LocalMessageCreatedEvent;

import com.medical.backend.service.TransactionDemoService;

@Component
public class MessageRelayJob {

    private static final Logger log = LoggerFactory.getLogger(MessageRelayJob.class);

    @Autowired
    private LocalMessageMapper localMessageMapper;

    @Autowired
    private RemoteOpLogMapper remoteOpLogMapper;

    @Autowired
    private OrdersMapper ordersMapper;

    @Autowired
    private TransactionDemoService transactionDemoService; // Inject Service for Transactional method

    // Run every 5 seconds to scan for pending messages
    // This is the "Safety Net" or "Recovery" mechanism.
    @Scheduled(fixedDelay = 5000)
    public void scanAndRelay() {
        // log.info("Scanning for pending local messages...");
        List<LocalMessage> messages = localMessageMapper.selectPendingMessages(10);
        for (LocalMessage msg : messages) {
            processMessage(msg);
        }
    }

    // Immediate Trigger via Event
    @Async
    @EventListener
    public void handleMessageCreated(LocalMessageCreatedEvent event) {
        log.info("Received immediate trigger for message ID: {}", event.getMessage().getId());
        processMessage(event.getMessage());
    }

    private void processMessage(LocalMessage msg) {
        // Put TraceID into MDC for logging
        if (msg.getTraceId() != null) {
            org.slf4j.MDC.put("traceId", msg.getTraceId());
        }

        try {
            log.info("Processing message ID: {}", msg.getId());

            // 1. EXECUTE REMOTE OPERATION (No Local Transaction)
            // Ideally this is Idempotent
            if (msg.getContent() != null && msg.getContent().startsWith("ORDER_PAYMENT_SUCCESS:")) {
                String[] parts = msg.getContent().split(":");
                Long orderId = Long.parseLong(parts[1]);

                // Simulate RPC / External Call
                doRemoteOperation("FULFILL_ORDER: " + msg.getContent());

                // 2. SETTLE LOCAL STATE (Atomic Transaction)
                // Update Order AND Update Message
                transactionDemoService.completeOrderAndMessage(orderId, msg.getId());

            } else {
                // Default handling for other messages
                doRemoteOperation(msg.getContent());

                // Manually ack if not using the specific order service method
                // Or create a generic ackService.ack(msgId)
                localMessageMapper.updateStatus(msg.getId(), "PROCESSED", msg.getRetryCount());
            }

            log.info("Message ID {} processed successfully.", msg.getId());

        } catch (Exception e) {
            log.error("Failed to process message ID {}", msg.getId(), e);
            // Increment retry count or mark FAILED
            localMessageMapper.updateStatus(msg.getId(), "PENDING", msg.getRetryCount() + 1);
        } finally {
            org.slf4j.MDC.remove("traceId");
        }
    }

    // Purely simulates the Remote RPC. No side effects on local business logic.
    public void doRemoteOperation(String content) {
        RemoteOpLog log = new RemoteOpLog();
        log.setContent(content);
        remoteOpLogMapper.insert(log);

        // Simulate network delay
        try {
            Thread.sleep(100);
        } catch (InterruptedException e) {
        }
    }

    // Previous processOrderFulfillment removed/merged into logic above
}
