package com.nabin.bankingwallet.idempotency.entity;

import com.nabin.bankingwallet.idempotency.IdempotencyStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

import jakarta.persistence.*;

@Entity
@Table(name = "idempotency_keys",
        indexes = {
                @Index(name = "idx_idempotency_user_key",
                        columnList = "user_id, key_value",
                        unique = true)
        })
@NoArgsConstructor
@Getter
@Setter
public class IdempotencyKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id",
            nullable = false)
    private Long userId;

    @Column(name = "key_value",
            nullable = false,
            length = 100)
    private String keyValue;

    @Column(name = "request_hash",
            nullable = false,
            length = 64)
    private String requestHash;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false,
            length = 20)
    private IdempotencyStatus status;

    @Column(name = "response_status")
    private Integer responseStatus;

    @Lob
    @Column(name = "response_body",
            columnDefinition = "TEXT")
    private String responseBody;

    @Column(name = "created_at",
            nullable = false,
            updatable = false)
    private Instant createdAt;


    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }
}