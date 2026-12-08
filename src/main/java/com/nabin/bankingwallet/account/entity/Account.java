package com.nabin.bankingwallet.account.entity;

import com.nabin.bankingwallet.account.AccountStatus;
import com.nabin.bankingwallet.user.entity.User;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.*;

@Entity
@Table(name = "accounts")
@Getter
@Setter
@NoArgsConstructor
public class Account {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY,
            optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "account_number",
            nullable = false,
            unique = true,
            length = 20)
    private String accountNumber;

    @Column(nullable = false,
            length = 3)
    private String currency;

    @Column(nullable = false,
            precision = 19,
            scale = 2)
    private BigDecimal balance = new BigDecimal("0.00");

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false,
            length = 20)
    private AccountStatus status = AccountStatus.ACTIVE;

    @Column(name = "daily_limit",
            nullable = false,
            precision = 19,
            scale = 2)
    private BigDecimal dailyLimit = new BigDecimal("5000.00");

    /**
     * Optimistic-lock column. The app uses pessimistic locks; this is a second safety net.
     */
    @Version
    private Long version;

    @Column(name = "created_at",
            nullable = false,
            updatable = false)
    private Instant createdAt;

    @Column(name = "frozen_at")
    private Instant frozenAt;

    @Column(name = "frozen_by")
    private Long frozenBy;

    public boolean isFrozen() {
        return status == AccountStatus.FROZEN;
    }

    public void freeze(Long frozenBy) {
        this.status = AccountStatus.FROZEN;
        this.frozenAt = Instant.now();
        this.frozenBy = frozenBy;
    }

    public void unfreeze() {
        this.status = AccountStatus.ACTIVE;
        this.frozenAt = null;
        this.frozenBy = null;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }
}
