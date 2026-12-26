package com.payflow.wallet.dto;

import java.math.BigDecimal;
import java.time.Instant;

import com.payflow.wallet.entity.Transaction;

public record TransactionResponse(
        Long id,
        String type,
        BigDecimal amount,
        String sourceEmail,
        String targetEmail,
        String idempotencyKey,
        Instant createdAt) {

    public static TransactionResponse from(Transaction t) {
        return new TransactionResponse(
                t.getId(),
                t.getType().name(),
                t.getAmount(),
                t.getSourceWallet() != null ? t.getSourceWallet().getUser().getEmail() : null,
                t.getTargetWallet() != null ? t.getTargetWallet().getUser().getEmail() : null,
                t.getIdempotencyKey(),
                t.getCreatedAt());
    }
}
