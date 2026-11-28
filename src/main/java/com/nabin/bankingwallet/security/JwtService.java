package com.nabin.bankingwallet.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class JwtService {
    private final SecretKey secretKey;
    @Getter
    private final long expirationSeconds;
    private final long refreshExpirationSeconds;

    // Token blacklist for revocation (in production, use Redis)
    private final ConcurrentHashMap<String, Instant> tokenBlacklist = new ConcurrentHashMap<>();


    public JwtService(
            @Value("${app.jwt.secret}")
            String secret,
            @Value("${app.jwt.expiration-seconds}")
            long expirationSeconds,
            @Value("${app.jwt.refresh-expiration-seconds:2592000}") // 30 days default
            long refreshExpirationSeconds) {

        if (expirationSeconds <= 0) {
            throw new IllegalArgumentException(
                    "JWT expiration must be greater than zero"
            );
        }
        if (refreshExpirationSeconds <= 0) {
            throw new IllegalArgumentException(
                    "Refresh token expiration must be greater than zero"
            );
        }

        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationSeconds = expirationSeconds;
        this.refreshExpirationSeconds = refreshExpirationSeconds;
    }

    public String generateToken(UserPrincipal userPrincipal) {
        long now = System.currentTimeMillis();
        String jti = UUID.randomUUID().toString();
        return Jwts
                .builder()
                .subject(userPrincipal.getEmail())
                .claim("role", userPrincipal.getUserRole().name())
                .claim("jti", jti) // Unique token ID for revocation
                .issuedAt(new Date(now))
                .expiration(new Date(now + expirationSeconds * 1000))
                .signWith(secretKey)
                .compact();
    }

    /**
     * Generates a refresh token with longer expiration.
     */
    public String generateRefreshToken(UserPrincipal userPrincipal) {
        long now = System.currentTimeMillis();
        String jti = UUID.randomUUID().toString();
        return Jwts
                .builder()
                .subject(userPrincipal.getEmail())
                .claim("type", "refresh")
                .claim("jti", jti)
                .issuedAt(new Date(now))
                .expiration(new Date(now + refreshExpirationSeconds * 1000))
                .signWith(secretKey)
                .compact();
    }

    public String extractUsername(String token) {
        return parse(token).getSubject();
    }

    public String extractTokenId(String token) {
        return parse(token).get("jti", String.class);
    }

    public boolean isValid(String token) {
        try {
            Claims claims = parse(token);

            // Check if token is blacklisted (revoked)
            String jti = claims.get("jti", String.class);
            if (jti != null && tokenBlacklist.containsKey(jti)) {
                return false;
            }

            // Check expiration
            Date expiration = claims.getExpiration();
            if (expiration != null && expiration.before(new Date())) {
                return false;
            }

            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Checks if a token is blacklisted (revoked).
     */
    public boolean isTokenRevoked(String token) {
        String jti = extractTokenId(token);
        return jti != null && tokenBlacklist.containsKey(jti);
    }

    /**
     * Revokes a token by adding it to the blacklist.
     * In production, use Redis with TTL matching token expiration.
     */
    public void revokeToken(String token) {
        String jti = extractTokenId(token);
        if (jti != null) {
            // Store with expiration to prevent memory leaks
            tokenBlacklist.put(jti, Instant.now().plusSeconds(expirationSeconds));
        }
    }

    /**
     * Cleans up expired blacklist entries (call periodically).
     */
    public void cleanupBlacklist() {
        Instant now = Instant.now();
        tokenBlacklist.entrySet().removeIf(entry -> entry.getValue().isBefore(now));
    }

    public long getExpiration(String token) {
        Date expiration = parse(token).getExpiration();

        return Math.max(
                0,
                (expiration.getTime() - System.currentTimeMillis()) / 1000
                       );
    }

    public Claims parse(String token) {
        return Jwts
                .parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
