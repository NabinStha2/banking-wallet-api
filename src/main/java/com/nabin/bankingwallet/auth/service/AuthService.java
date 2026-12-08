package com.nabin.bankingwallet.auth.service;

import com.nabin.bankingwallet.account.entity.Account;
import com.nabin.bankingwallet.audit.service.AuditService;
import com.nabin.bankingwallet.auth.dto.request.LoginRequest;
import com.nabin.bankingwallet.auth.dto.response.LoginResponse;
import com.nabin.bankingwallet.common.exception.AccountLockedException;
import com.nabin.bankingwallet.security.WalletSessions;
import com.nabin.bankingwallet.user.entity.User;
import com.nabin.bankingwallet.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final WalletSessions sessions;
    private final AuditService audit;
    private final UserRepository userRepository;

    @Value("${app.security.max-failed-attempts:5}")
    private int maxAttempts;

    @Value("${app.security.lockout-duration-minutes:15}")
    private long lockoutMinutes;

    @Transactional(noRollbackFor = BadCredentialsException.class)
    public LoginResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        Optional<User> existingUser = userRepository.findByEmailForUpdate(email);
        if (existingUser.filter(User::isLocked).isPresent()) {
            throw new AccountLockedException("Account temporarily locked");
        }
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.password()));
        } catch (BadCredentialsException e) {
            existingUser.ifPresent(user -> user.recordFailedLoginAttempt(maxAttempts, Duration.ofMinutes(lockoutMinutes)));
            audit.record(existingUser.map(User::getId).orElse(null), "LOGIN_FAILED", "User", null, null);
            throw e;
        }
        User user = existingUser.orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        user.resetFailedLoginAttempts();
        audit.record(user.getId(), "LOGIN_SUCCESS", "User", user.getId().toString(), null);
        return sessions.open(user);
    }

    public LoginResponse refreshToken(String token) {
        return sessions.refresh(token);
    }

    public void logout(String token) {
        sessions.logout(token);
    }
}
