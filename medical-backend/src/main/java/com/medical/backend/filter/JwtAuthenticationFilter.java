package com.medical.backend.filter;

import com.medical.backend.util.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Component
public class JwtAuthenticationFilter implements WebFilter {

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    @SuppressWarnings("null") // Suppress null analysis warnings for Reactor types if standard annotations are
                              // missing
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // 1. Allow public paths (Auth endpoints)
        if (path.startsWith("/api/auth/")) {
            return chain.filter(exchange);
        }

        // 2. Allow OPTIONS requests (handled by CORS config usually)
        if (request.getMethod().matches("OPTIONS")) {
            return chain.filter(exchange);
        }

        // 3. Extract and Validate Token
        String authToken = null;
        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            authToken = authHeader.substring(7);
        } else {
            // Check query parameter for EventSource (SSE) support
            authToken = request.getQueryParams().getFirst("token");
        }

        if (authToken != null) {
            System.out.println("Token: " + authToken);
            if (jwtUtil.isTokenValid(authToken)) {
                // Token is valid, proceed
                // Optionally extract username and set in attributes for Controllers to use
                try {
                    String username = jwtUtil.extractUsername(authToken);
                    exchange.getAttributes().put("username", username);

                    // Also put in Reactor Context for AOP/cross-cutting concerns
                    return chain.filter(exchange)
                            .contextWrite(reactor.util.context.Context.of("username", username));

                } catch (Exception e) {
                    // double check failed
                    return onError(exchange, HttpStatus.UNAUTHORIZED);
                }
            }
        }

        // 4. If we are here, authentication failed
        return onError(exchange, HttpStatus.UNAUTHORIZED);
    }

    private Mono<Void> onError(ServerWebExchange exchange, HttpStatus httpStatus) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(httpStatus);
        // Ensure frontend can actually read this 401 error by adding CORS headers
        response.getHeaders().add("Access-Control-Allow-Origin", "*");
        response.getHeaders().add("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        response.getHeaders().add("Access-Control-Allow-Headers", "*");
        return response.setComplete();
    }
}
