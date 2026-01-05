package com.medical.backend.controller;

import com.medical.backend.service.TransactionDemoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/demo")
public class TransactionDemoController {

    @Autowired
    private TransactionDemoService transactionDemoService;

    @PostMapping("/deduct")
    @com.medical.backend.annotation.RateLimit(userCapacity = 2, userRate = 2) // Strict limit for money ops
    public Mono<String> deduct(@RequestParam Long userId, @RequestParam BigDecimal amount) {
        return Mono.deferContextual(ctx -> {
            String traceId = ctx.getOrDefault(com.medical.backend.common.TraceContext.TRACE_ID_KEY, "");
            return Mono.fromRunnable(() -> {
                transactionDemoService.deductAndSchedule(userId, amount, traceId);
            });
        }).thenReturn("Deduction successful, message scheduled.");
    }

    @PostMapping("/order/create")
    public Mono<String> createOrder(@RequestParam Long userId, @RequestParam BigDecimal amount) {
        return Mono.fromCallable(() -> transactionDemoService.createOrder(userId, amount))
                .map(order -> "Order Created with ID: " + order.getId());
    }

    @PostMapping("/order/pay")
    public Mono<String> payOrder(@RequestParam Long orderId) {
        return Mono.deferContextual(ctx -> {
            String traceId = ctx.getOrDefault(com.medical.backend.common.TraceContext.TRACE_ID_KEY, "");
            return Mono.fromRunnable(() -> {
                transactionDemoService.payOrder(orderId, traceId);
            });
        }).thenReturn("Order paid, state advanced to PROCESSING, message scheduled.");
    }

    @PostMapping("/manual-transfer")
    public Mono<String> manualTransfer(@RequestParam Long userId, @RequestParam BigDecimal amount) {
        return Mono.fromCallable(() -> transactionDemoService.manualDeductAndOrder(userId, amount));
    }
}
