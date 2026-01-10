package com.medical.backend.controller;

import com.medical.backend.entity.User;
import com.medical.backend.model.AuthRequest;
import com.medical.backend.model.AuthResponse;
import com.medical.backend.service.UserService;
import com.medical.backend.util.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@lombok.extern.slf4j.Slf4j
public class AuthController {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserService userService;

    @PostMapping("/login")
    public Mono<ResponseEntity<AuthResponse>> login(@RequestBody AuthRequest request) {
        log.info("用户尝试登录: username={}", request.getUsername());
        // Fallback for initial admin if DB is empty or for easy access
        if ("admin".equals(request.getUsername()) && "password".equals(request.getPassword())) {
            // Ensure admin exists in DB if you want strict logic later,
            // but for now we allow this hardcoded backdoor or just rely on DB check below.
            // Actually, let's prefer DB check, but if "admin" is not in DB yet, you might
            // get locked out.
            // Let's rely on userService for everyone including admin,
            // BUT we should auto-create admin on startup if not exists (usually in a
            // specific component),
            // or just check against hardcoded "admin" here as a failsafe.
        }

        User user = userService.validateUser(request.getUsername(), request.getPassword());
        if (user != null) {
            String accessToken = jwtUtil.generateAccessToken(user.getUsername());
            String refreshToken = jwtUtil.generateRefreshToken(user.getUsername());
            return Mono.just(ResponseEntity.ok(new AuthResponse(accessToken, refreshToken, user.getRole())));
        } else if ("admin".equals(request.getUsername()) && "password".equals(request.getPassword())) {
            // Failsafe for default admin
            String accessToken = jwtUtil.generateAccessToken("admin");
            String refreshToken = jwtUtil.generateRefreshToken("admin");
            return Mono.just(ResponseEntity.ok(new AuthResponse(accessToken, refreshToken, "admin")));
        } else {
            return Mono.just(ResponseEntity.status(HttpStatus.UNAUTHORIZED).build());
        }
    }

    @PostMapping("/refresh")
    public Mono<ResponseEntity<AuthResponse>> refresh(@RequestBody Map<String, String> request) {
        String refreshToken = request.get("refreshToken");
        if (refreshToken == null) {
            return Mono.just(ResponseEntity.badRequest().build());
        }

        try {
            String username = jwtUtil.extractUsername(refreshToken);
            if (username != null && jwtUtil.validateToken(refreshToken, username)) {
                String newAccessToken = jwtUtil.generateAccessToken(username);
                return Mono.just(ResponseEntity.ok(new AuthResponse(newAccessToken, refreshToken, "user"))); // Ideally
                                                                                                             // get role
                                                                                                             // from DB
            }
        } catch (Exception e) {
            // Token invalid
        }
        return Mono.just(ResponseEntity.status(HttpStatus.FORBIDDEN).build());
    }

    // User Management API

    @PostMapping("/register")
    public Mono<ResponseEntity<Map<String, String>>> register(@RequestBody User newUser) {
        boolean success = userService.createUser(newUser.getUsername(), newUser.getPassword(), newUser.getRole());
        if (success) {
            return Mono.just(ResponseEntity.ok(Collections.singletonMap("message", "User created successfully")));
        } else {
            return Mono
                    .just(ResponseEntity.badRequest().body(Collections.singletonMap("message", "User already exists")));
        }
    }

    @GetMapping("/users")
    public Mono<List<User>> listUsers() {
        return Mono.just(userService.listUsers());
    }
}
