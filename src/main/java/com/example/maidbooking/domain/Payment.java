package com.example.maidbooking.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Payment(UUID id, UUID bookingId, PaymentMethod method, PaymentStatus status,
                      BigDecimal amount, String gatewayReference, Instant createdAt) {
    public Payment {
        Objects.requireNonNull(id, "id is required");
        Objects.requireNonNull(bookingId, "bookingId is required");
        Objects.requireNonNull(method, "method is required");
        Objects.requireNonNull(status, "status is required");
        Objects.requireNonNull(amount, "amount is required");
        Objects.requireNonNull(gatewayReference, "gatewayReference is required");
        Objects.requireNonNull(createdAt, "createdAt is required");
    }

    public Payment refund() {
        if (status != PaymentStatus.SUCCEEDED) {
            throw new IllegalStateException("Only successful payments can be refunded");
        }
        return new Payment(id, bookingId, method, PaymentStatus.REFUNDED, amount, gatewayReference, createdAt);
    }
}
