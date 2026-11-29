package com.nabin.bankingwallet.auth;


import com.nabin.bankingwallet.audit.AuditService;
import com.nabin.bankingwallet.auth.dto.request.LoginRequest;
import com.nabin.bankingwallet.auth.dto.request.RegisterRequestDto;
import com.nabin.bankingwallet.auth.dto.request.ResendVerificationRequest;
import com.nabin.bankingwallet.auth.dto.request.VerifyEmailRequest;
import com.nabin.bankingwallet.auth.dto.response.LoginResponse;
import com.nabin.bankingwallet.auth.verification.EmailVerificationService;
import com.nabin.bankingwallet.user.UserService;
import com.nabin.bankingwallet.user.dto.UserResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
    private final AuditService auditService;

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @Valid
            @RequestBody
            RegisterRequestDto registerRequestDto) {
        UserResponse response = userService.register(registerRequestDto);

        auditService.record(null, "USER_REGISTERED", "User", String.valueOf(response.id()),
                "User registered with email: " + registerRequestDto.email());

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
        try {
            LoginResponse response = authService.login(loginRequest);

            auditService.record(null, "LOGIN_SUCCESS", "User", null,
                    "User logged in: " + loginRequest.email());

            return ResponseEntity
                    .ok()
                    .body(response);
        } catch (org.springframework.security.authentication.BadCredentialsException e) {
            auditService.record(null, "LOGIN_FAILED", "User", null,
                    "Failed login attempt for email: " + loginRequest.email());
            throw e;
        }
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refreshToken(
            @RequestHeader("Authorization") String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String refreshToken = authHeader.substring(7);
        return ResponseEntity.ok(authService.refreshToken(refreshToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestHeader("Authorization") String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        String accessToken = authHeader.substring(7);
        authService.logout(accessToken);
        return ResponseEntity.noContent().build();
    }
}