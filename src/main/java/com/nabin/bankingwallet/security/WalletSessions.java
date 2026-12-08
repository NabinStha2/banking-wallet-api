package com.nabin.bankingwallet.security;

import static com.nabin.bankingwallet.security.JwtService.Purpose.ACCESS;
import static com.nabin.bankingwallet.security.JwtService.Purpose.REFRESH;

import com.nabin.bankingwallet.auth.dto.response.LoginResponse;
import com.nabin.bankingwallet.user.entity.User;
import com.nabin.bankingwallet.user.repository.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
public class WalletSessions {
    private final JdbcClient db;
    private final JwtService jwt;
    private final UserRepository userRepository;
    private final Clock clock;
    private final long accessSeconds;
    private final long sessionSeconds;

    public WalletSessions(JdbcClient db, JwtService jwt, UserRepository userRepository, Clock clock,
                          @Value("${app.jwt.expiration-seconds}")
                          long accessSeconds,
                          @Value("${app.jwt.refresh-expiration-seconds:2592000}")
                          long sessionSeconds) {
        if (accessSeconds <= 0 || sessionSeconds <= 0) {
            throw new IllegalArgumentException("Token lifetimes must be positive");
        }
        this.db = db;
        this.jwt = jwt;
        this.userRepository = userRepository;
        this.clock = clock;
        this.accessSeconds = accessSeconds;
        this.sessionSeconds = sessionSeconds;
    }

    private static String uniqueId() {
        return UUID
                .randomUUID()
                .toString();
    }

    private static BadCredentialsException invalid() {
        return new BadCredentialsException("Invalid session");
    }

    @Transactional
    public LoginResponse open(User user) {
        Instant expires = clock
                .instant()
                .truncatedTo(ChronoUnit.SECONDS)
                .plusSeconds(sessionSeconds);
        JwtService.Token refresh = new JwtService.Token(user.getId(), user.getUserRole(),
                                                        uniqueId(), uniqueId(), expires);
        db
                .sql("INSERT INTO wallet_sessions (id, user_id, refresh_id, expires_at) VALUES (?, ?, ?, ?)")
                .params(refresh.sessionId(), user.getId(), refresh.id(), Timestamp.from(expires))
                .update();
        return issuePair(refresh);
    }

    @Transactional(noRollbackFor = BadCredentialsException.class)
    public LoginResponse refresh(String encoded) {
        JwtService.Token old = jwt.verify(encoded, REFRESH);
        User user = userRepository
                .findById(old.userId())
                .orElseThrow(WalletSessions::invalid);
        if (old.role() != user.getUserRole() || !user.isEnabled() || !user.isEmailVerified() ||
            user.isLocked()) {
            throw invalid();
        }
        JwtService.Token next = new JwtService.Token(old.userId(), old.role(), old.sessionId(),
                                                     uniqueId(), old.expiresAt());
        int updated = db
                .sql("""
                             UPDATE wallet_sessions SET refresh_id = ?
                             WHERE id = ? AND user_id = ? AND refresh_id = ? AND expires_at > ?
                             """)
                .params(next.id(), old.sessionId(), old.userId(), old.id(),
                        Timestamp.from(clock.instant()))
                .update();
        if (updated == 0) {
            // A signed predecessor has been presented again. End this login session.
            close(old);
            throw invalid();
        }
        return issuePair(next);
    }

    @Transactional(readOnly = true)
    public UserPrincipal authenticate(String encoded) {
        JwtService.Token token = jwt.verify(encoded, ACCESS);
        boolean active = db
                                 .sql("""
                                              SELECT COUNT(*) FROM wallet_sessions WHERE id = ? AND user_id = ? AND expires_at > ?
                                              """)
                                 .params(token.sessionId(), token.userId(),
                                         Timestamp.from(clock.instant()))
                                 .query(Long.class)
                                 .single() == 1;
        if (!active) {
            throw invalid();
        }
        return userRepository
                .findById(token.userId())
                .map(UserPrincipal::new)
                .filter(p -> p.isEnabled() && p.getUserRole() == token.role())
                .orElseThrow(WalletSessions::invalid);
    }

    @Transactional
    public void logout(String encoded) {
        close(jwt.verify(encoded, ACCESS));
    }

    private void close(JwtService.Token token) {
        db
                .sql("DELETE FROM wallet_sessions WHERE id = ? AND user_id = ?")
                .params(token.sessionId(), token.userId())
                .update();
    }

    @Scheduled(cron = "0 15 3 * * *",
            zone = "UTC")
    public void purgeExpired() {
        db
                .sql("DELETE FROM wallet_sessions WHERE expires_at <= ?")
                .param(Timestamp.from(clock.instant()))
                .update();
    }

    private LoginResponse issuePair(JwtService.Token refresh) {
        Instant now = clock
                .instant()
                .truncatedTo(ChronoUnit.SECONDS);
        long ttl = Math.min(accessSeconds, ChronoUnit.SECONDS.between(now, refresh.expiresAt()));
        if (ttl <= 0) {
            throw invalid();
        }
        JwtService.Token access = new JwtService.Token(refresh.userId(), refresh.role(),
                                                       refresh.sessionId(),
                                                       uniqueId(), now.plusSeconds(ttl));
        return new LoginResponse(jwt.issue(ACCESS, access), jwt.issue(REFRESH, refresh), "Bearer",
                                 ttl);
    }
}
