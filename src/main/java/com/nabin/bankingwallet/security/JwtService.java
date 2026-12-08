package com.nabin.bankingwallet.security;

import com.nabin.bankingwallet.user.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {
    private final SecretKey key;

    public JwtService(
            @Value("${app.jwt.secret}")
            String secret) {
        key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String issue(Purpose purpose, Token token) {
        return Jwts
                .builder()
                .issuer("banking-wallet-api")
                .audience()
                .add("banking-wallet-api")
                .and()
                .subject(token
                                 .userId()
                                 .toString())
                .id(token.id())
                .claim("role", token
                        .role()
                        .name())
                .claim("type", purpose.name())
                .claim("sid", token.sessionId())
                .issuedAt(new Date())
                .expiration(Date.from(token.expiresAt()))
                .signWith(key)
                .compact();
    }

    public Token verify(String encoded, Purpose purpose) {
        try {
            Claims claims = Jwts
                    .parser()
                    .verifyWith(key)
                    .requireIssuer("banking-wallet-api")
                    .requireAudience("banking-wallet-api")
                    .require("type", purpose.name())
                    .build()
                    .parseSignedClaims(encoded)
                    .getPayload();
            String role = claims.get("role", String.class);
            String sid = claims.get("sid", String.class);
            if (role == null || sid == null || sid.isBlank() || claims.getId() == null ||
                claims.getExpiration() == null) {
                throw new BadCredentialsException("Invalid token");
            }
            return new Token(Long.valueOf(claims.getSubject()), Role.valueOf(role), sid,
                             claims.getId(),
                             claims
                                     .getExpiration()
                                     .toInstant());
        } catch (JwtException | IllegalArgumentException e) {
            throw new BadCredentialsException("Invalid token");
        }
    }

    public enum Purpose {ACCESS, REFRESH}

    public record Token(Long userId, Role role, String sessionId, String id, Instant expiresAt) {
    }
}
