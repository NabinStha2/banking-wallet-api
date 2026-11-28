package com.nabin.bankingwallet.auth;

import com.nabin.bankingwallet.auth.dto.request.LoginRequest;
import com.nabin.bankingwallet.auth.dto.response.LoginResponse;
import com.nabin.bankingwallet.common.exception.AccountLockedException;
import com.nabin.bankingwallet.security.JwtService;
import com.nabin.bankingwallet.security.UserPrincipal;
import com.nabin.bankingwallet.user.User;
import com.nabin.bankingwallet.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;

    public LoginResponse login(LoginRequest loginRequest) {
        String email = loginRequest.email().trim().toLowerCase(Locale.ROOT);

        // Check if user exists and account is locked BEFORE authentication
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));

        if (user.isLocked()) {
            throw new AccountLockedException(
                    "Account temporarily locked due to too many failed attempts. Try again in 15 minutes.");
        }

        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, loginRequest.password()));

            // Successful authentication - reset failed attempts
            String authenticatedEmail = authentication.getName();
            userRepository.findByEmail(authenticatedEmail)
                    .ifPresent(User::resetFailedLoginAttempts);

            UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
            String accessToken = jwtService.generateToken(userPrincipal);
            String refreshToken = jwtService.generateRefreshToken(userPrincipal);
            return new LoginResponse(accessToken, refreshToken, "Bearer", jwtService.getExpirationSeconds());

        } catch (BadCredentialsException e) {
            // Increment failed login attempts
            userRepository.findByEmail(email)
                    .ifPresent(User::recordFailedLoginAttempt);
            throw new BadCredentialsException("Invalid credentials");
        }
    }

    public LoginResponse refreshToken(String refreshToken) {
        if (!jwtService.isValid(refreshToken)) {
            throw new BadCredentialsException("Invalid or expired refresh token");
        }

        String email = jwtService.extractUsername(refreshToken);
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadCredentialsException("User not found"));

        if (user.isLocked()) {
            throw new com.nabin.bankingwallet.common.exception.AccountLockedException(
                    "Account temporarily locked due to too many failed attempts. Try again in 15 minutes.");
        }

        // Revoke the old refresh token
        jwtService.revokeToken(refreshToken);

        // Generate new tokens
        UserPrincipal userPrincipal = new UserPrincipal(user);
        String newAccessToken = jwtService.generateToken(userPrincipal);
        String newRefreshToken = jwtService.generateRefreshToken(userPrincipal);

        return new LoginResponse(newAccessToken, newRefreshToken, "Bearer", jwtService.getExpirationSeconds());
    }

    public void logout(String accessToken) {
        // Revoke the access token
        jwtService.revokeToken(accessToken);
    }
}
