package com.nabin.bankingwallet.user.entity;

import com.nabin.bankingwallet.account.entity.Account;
import com.nabin.bankingwallet.user.Role;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.hibernate.annotations.JdbcTypeCode;

import java.time.Duration;
import java.time.Instant;

import jakarta.persistence.*;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false,
            unique = true)
    private String email;

    @Column(name = "password_hash",
            nullable = false,
            length = 100)
    private String passwordHash;

    @Column(name = "full_name",
            nullable = false,
            length = 120)
    private String fullName;

    @Column(name = "user_role",
            length = 20)
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    private Role userRole;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "created_at",
            nullable = false,
            updatable = false)
    private Instant createdAt;

    @Column(name = "email_verified",
            nullable = false)
    private boolean emailVerified = false;

    @Column(name = "last_login")
    private Instant lastLogin;

    /**
     * Account lockout fields for brute force protection
     */
    @Column(name = "failed_login_attempts")
    private int failedLoginAttempts = 0;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    /**
     * Optimistic-lock column. Updated on every entity change.
     */
    @Version
    private Long version;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    /**
     * Checks if the account is currently locked due to failed login attempts.
     */
    public boolean isLocked() {
        return lockedUntil != null && lockedUntil.isAfter(Instant.now());
    }

    /**
     * Increments failed login attempts and locks account if threshold exceeded.
     */
    public void recordFailedLoginAttempt(int maxAttempts, Duration lockoutDuration) {
        if (lockedUntil != null && !isLocked()) {
            resetFailedLoginAttempts();
        }
        this.failedLoginAttempts++;
        if (this.failedLoginAttempts >= maxAttempts) {
            this.lockedUntil = Instant
                    .now()
                    .plus(lockoutDuration);
        }
    }

    /**
     * Resets failed login attempts on successful login.
     */
    public void resetFailedLoginAttempts() {
        this.failedLoginAttempts = 0;
        this.lockedUntil = null;
    }
}
