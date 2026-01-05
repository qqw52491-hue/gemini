package com.medical.backend.filter;

import com.medical.backend.common.TraceContext;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.util.context.Context;

import java.util.UUID;

@Component
@Order(-100) // Execute before Auth filter
public class TraceWebFilter implements WebFilter {

    @Override
    @SuppressWarnings("null")
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String traceId = exchange.getRequest().getHeaders().getFirst(TraceContext.TRACE_ID_HEADER);
        if (traceId == null || traceId.isEmpty()) {
            traceId = UUID.randomUUID().toString().replace("-", "");
        }

        // Add to response header
        ServerHttpResponse response = exchange.getResponse();
        response.getHeaders().add(TraceContext.TRACE_ID_HEADER, traceId);

        String finalTraceId = traceId;

        // In WebFlux, we use Context to propagate data
        // For logging (MDC), it's tricky without micrometer-tracing, but we can try to
        // hook it
        // For this demo, we primarily ensure it's in Reactor Context so we can retrieve
        // it in Service
        return chain.filter(exchange)
                .contextWrite(Context.of(
                        TraceContext.TRACE_ID_KEY, finalTraceId,
                        "serverWebExchange", exchange // 供 AOP Aspect 使用
                ))
                .doOnEach(signal -> {
                    if (signal.isOnNext() || signal.isOnError()) {
                        // This is a best-effort to put it in MDC for logging within reactive operators
                        // Note: This only works for the duration of this signal processing on this
                        // thread
                        try (MDC.MDCCloseable c = MDC.putCloseable("traceId", finalTraceId)) {
                            // MDC context is effectively local to this hook execution
                        }
                    }
                });
    }
}
