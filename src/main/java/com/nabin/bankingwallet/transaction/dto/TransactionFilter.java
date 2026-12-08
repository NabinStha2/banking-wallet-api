package com.nabin.bankingwallet.transaction.dto;

import com.nabin.bankingwallet.transaction.TransactionType;

import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionFilter(TransactionType type, BigDecimal minAmount,
                                BigDecimal maxAmount,
                                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
                                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
}
