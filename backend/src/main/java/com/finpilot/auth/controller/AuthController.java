package com.finpilot.auth.controller;

import com.finpilot.auth.dto.AuthDtos;
import com.finpilot.auth.service.AuthService;
import com.finpilot.common.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    @Value("${spring.security.oauth2.client.registration.google.client-id:disabled}")
    private String googleClientId;
    @Value("${spring.security.oauth2.client.registration.facebook.client-id:disabled}")
    private String facebookClientId;

    public AuthController(AuthService auth) { this.auth = auth; }

    @GetMapping("/providers")
    ApiResponse<Map<String, Boolean>> providers() {
        return ApiResponse.ok(Map.of("google", configured(googleClientId), "facebook", configured(facebookClientId)));
    }

    private boolean configured(String clientId) {
        return clientId != null && !clientId.isBlank() && !clientId.equals("disabled");
    }

    @PostMapping("/register")
    ApiResponse<Void> register(@Valid @RequestBody AuthDtos.RegisterRequest request) {
        auth.register(request);
        return ApiResponse.ok("Registration successful. Verify your email to sign in.", null);
    }

    @PostMapping("/login")
    ApiResponse<AuthDtos.TokenResponse> login(@Valid @RequestBody AuthDtos.LoginRequest request, HttpServletRequest servletRequest) {
        return ApiResponse.ok(auth.login(request, servletRequest.getHeader("User-Agent"), servletRequest.getRemoteAddr()));
    }

    @PostMapping("/refresh")
    ApiResponse<AuthDtos.TokenResponse> refresh(@Valid @RequestBody AuthDtos.TokenRequest request, HttpServletRequest servletRequest) {
        return ApiResponse.ok(auth.refresh(request.refreshToken(), servletRequest.getHeader("User-Agent")));
    }

    @PostMapping("/logout")
    ApiResponse<Void> logout(@Valid @RequestBody AuthDtos.TokenRequest request) {
        auth.logout(request.refreshToken());
        return ApiResponse.ok("Signed out", null);
    }

    @GetMapping("/verify-email")
    ApiResponse<Void> verify(@RequestParam String token) {
        auth.verifyEmail(token);
        return ApiResponse.ok("Email verified", null);
    }

    @PostMapping("/resend-verification")
    ApiResponse<Void> resend(@Valid @RequestBody AuthDtos.EmailRequest request, HttpServletRequest servletRequest) {
        auth.resendVerification(request.email(), servletRequest.getRemoteAddr());
        return ApiResponse.ok("If the account needs verification, an email has been sent", null);
    }

    @PostMapping("/forgot-password")
    ApiResponse<Void> forgot(@Valid @RequestBody AuthDtos.EmailRequest request, HttpServletRequest servletRequest) {
        auth.forgotPassword(request.email(), servletRequest.getRemoteAddr());
        return ApiResponse.ok("If an account exists, a reset email has been sent", null);
    }

    @PostMapping("/reset-password")
    ApiResponse<Void> reset(@Valid @RequestBody AuthDtos.ResetPasswordRequest request) {
        auth.resetPassword(request.token(), request.newPassword());
        return ApiResponse.ok("Password reset", null);
    }
}
