package com.nabin.bankingwallet.admin.dto;

import jakarta.validation.constraints.Size;

public record FreezeRequest(@Size(max = 255) String reason) {
}