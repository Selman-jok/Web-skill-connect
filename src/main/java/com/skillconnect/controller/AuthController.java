package com.skillconnect.controller;

import com.skillconnect.common.ApiResponse;
import com.skillconnect.config.AppProperties;
import com.skillconnect.config.AuthenticatedUser;
import com.skillconnect.config.BearerAuthFilter;
import com.skillconnect.dto.AuthDtos.*;
import com.skillconnect.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Registration, login, session management, and password recovery")
public class AuthController {
    private final AuthService authService;
    private final AppProperties props;

    public AuthController(AuthService authService, AppProperties props) {
        this.authService = authService;
        this.props = props;
    }

    @GetMapping("/demo-config")
    @Operation(summary = "Get development demo login availability and account list")
    public ApiResponse<Map<String, Object>> demoConfig() {
        if (!props.isEnableDemoLogin()) {
            return ApiResponse.of(Map.of("enabled", false, "accounts", List.of()));
        }
        return ApiResponse.of(Map.of(
            "enabled", true,
            "defaultPassword", props.getDemoPassword(),
            "accounts", List.of(
                Map.of("role", "customer", "label", "Customer", "email", "demo-customer@example.test"),
                Map.of("role", "worker", "label", "Approved worker", "email", "demo-worker@example.test"),
                Map.of("role", "pending_worker", "label", "Pending worker", "email", "demo-pending-worker@example.test"),
                Map.of("role", "admin", "label", "Administrator", "email", "demo-admin@example.test")
            )
        ));
    }

    @PostMapping("/register")
    @Operation(summary = "Register a new customer or worker account")
    public ResponseEntity<ApiResponse<AuthenticatedUser.UserView>> register(
            @Valid @RequestBody RegisterRequest req, HttpServletRequest httpReq) {
        authService.authLimit("register:" + BearerAuthFilter.sha256Hex(httpReq.getRemoteAddr()), 30);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.of(authService.register(req)));
    }

    @PostMapping("/login")
    @Operation(summary = "Sign in with email and password to receive a Bearer token")
    public ApiResponse<AuthService.LoginResponse> login(
            @Valid @RequestBody LoginRequest req, HttpServletRequest httpReq) {
        String email = req.email().trim().toLowerCase();
        authService.authLimit("login-ip:" + BearerAuthFilter.sha256Hex(httpReq.getRemoteAddr()), 120);
        authService.authLimit("login-email:" + BearerAuthFilter.sha256Hex(email), 15);
        return ApiResponse.of(authService.login(email, req.password()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Revoke the current Bearer session token")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal AuthenticatedUser user) {
        authService.logout(user.tokenHash());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @Operation(summary = "Get the currently authenticated user profile")
    public ApiResponse<AuthenticatedUser.UserView> me(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.of(user.toView());
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Initiate password recovery email")
    public ResponseEntity<ApiResponse<Map<String, Boolean>>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest req, HttpServletRequest httpReq) {
        String email = req.email().trim().toLowerCase();
        authService.authLimit("reset-ip:" + BearerAuthFilter.sha256Hex(httpReq.getRemoteAddr()), 30);
        authService.authLimit("reset-email:" + BearerAuthFilter.sha256Hex(email), 5);
        authService.initiateReset(email);
        return ResponseEntity.accepted().body(ApiResponse.of(Map.of("accepted", true)));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Complete password reset using a token")
    public ResponseEntity<Void> resetPassword(
            @Valid @RequestBody ResetPasswordRequest req, HttpServletRequest httpReq) {
        authService.authLimit("reset-confirm:" + BearerAuthFilter.sha256Hex(httpReq.getRemoteAddr()), 30);
        authService.resetPassword(req.token(), req.password());
        return ResponseEntity.noContent().build();
    }
}
