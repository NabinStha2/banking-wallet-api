package com.nabin.bankingwallet.auth.controller;

import com.nabin.bankingwallet.auth.dto.request.LoginRequest;
import com.nabin.bankingwallet.auth.dto.request.RegisterRequestDto;
import com.nabin.bankingwallet.auth.dto.request.ResendVerificationRequest;
import com.nabin.bankingwallet.auth.dto.request.VerifyEmailRequest;
import com.nabin.bankingwallet.auth.dto.response.LoginResponse;
import com.nabin.bankingwallet.auth.service.AuthService;
import com.nabin.bankingwallet.auth.verification.service.EmailVerificationService;
import com.nabin.bankingwallet.user.dto.response.UserResponse;
import com.nabin.bankingwallet.user.service.UserService;
import lombok.RequiredArgsConstructor;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final UserService userService;
    private final EmailVerificationService emailVerificationService;
    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @Valid
            @RequestBody
            RegisterRequestDto registerRequestDto) {
        UserResponse response = userService.register(registerRequestDto);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Void> verifyEmail(
            @Valid
            @RequestBody
            VerifyEmailRequest request) {
        emailVerificationService.verify(request.token());
        return ResponseEntity
                .noContent()
                .build();
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<Void> resendVerification(
            @Valid
            @RequestBody
            ResendVerificationRequest request) {
        emailVerificationService.resendVerification(request.email());
        return ResponseEntity
                .accepted()
                .build();
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid
            @RequestBody
            LoginRequest loginRequest) {
        return ResponseEntity.ok(authService.login(loginRequest));
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refreshToken(
            @RequestHeader(name = "Authorization", required = false) String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String refreshToken = authHeader.substring(7);
        return ResponseEntity.ok(authService.refreshToken(refreshToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader(name = "Authorization", required = false) String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String accessToken = authHeader.substring(7);
        authService.logout(accessToken);
        return ResponseEntity.noContent().build();
    }
}