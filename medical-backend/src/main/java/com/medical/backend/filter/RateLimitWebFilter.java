package com.medical.backend.filter;

import com.medical.backend.service.ratelimit.RedisRateLimiter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Component
@Order(10) // Run after Auth filter
public class RateLimitWebFilter implements WebFilter {

    @Autowired
    private RedisRateLimiter rateLimiter;

    @Override
    @SuppressWarnings("null")
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        // Rate limit per user if authenticated
        String username = exchange.getAttribute("username");

        if (username != null) {
            // Capacity 5, Refill 5 tokens/sec => Max 5 req/sec burst
            boolean allowed = rateLimiter.isAllowed(username, 5, 5);
            if (!allowed) {
                exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                return exchange.getResponse().setComplete();
            }
        }

        return chain.filter(exchange);
    }
}
