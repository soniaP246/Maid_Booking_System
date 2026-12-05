package com.example.maidbooking.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Booking(UUID id, UUID maidId, Slot slot, BookingType type, UUID seriesId,
                      BookingStatus status, BigDecimal amount, Instant createdAt) {
    public Booking {
        Objects.requireNonNull(id, "id is required");
        Objects.requireNonNull(maidId, "maidId is required");
        Objects.requireNonNull(slot, "slot is required");
        Objects.requireNonNull(type, "type is required");
        Objects.requireNonNull(status, "status is required");
        Objects.requireNonNull(amount, "amount is required");
        Objects.requireNonNull(createdAt, "createdAt is required");
    }

    public Booking cancel() {
        if (status == BookingStatus.CANCELLED) {
            throw new IllegalStateException("Booking is already cancelled");
        }
        return new Booking(id, maidId, slot, type, seriesId, BookingStatus.CANCELLED, amount, createdAt);
    }
}
