package com.example.maidbooking.domain;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public final class Domain {
    private Domain() {}

    public record Slot(LocalDateTime start, LocalDateTime end) {
        public Slot { if (start == null || end == null || !end.isAfter(start)) throw new IllegalArgumentException("Slot end must be after start"); }
        public boolean overlaps(Slot other) { return start.isBefore(other.end) && other.start.isBefore(end); }
        public boolean containedBy(Slot other) { return !start.isBefore(other.start) && !end.isAfter(other.end); }
    }
    public record AvailabilityWindow(Slot slot) {
        public AvailabilityWindow { Objects.requireNonNull(slot); }
    }
    public record Maid(UUID id, String name, String locality, String gender, Set<String> skills,
                       Set<String> services, BigDecimal hourlyRate, double rating, List<AvailabilityWindow> availability) {
        public Maid {
            Objects.requireNonNull(id); name = required(name, "name"); locality = required(locality, "locality");
            gender = gender == null ? "UNSPECIFIED" : gender.trim().toUpperCase(Locale.ROOT);
            skills = normalized(skills); services = normalized(services);
            if (hourlyRate == null || hourlyRate.signum() < 0) throw new IllegalArgumentException("hourlyRate must be non-negative");
            if (rating < 0 || rating > 5) throw new IllegalArgumentException("rating must be between 0 and 5");
            availability = availability == null ? List.of() : List.copyOf(availability);
            if (services.isEmpty()) throw new IllegalArgumentException("At least one service is required");
        }
    }
    public enum BookingType { INSTANT, SCHEDULED, RECURRING }
    public enum BookingStatus { CONFIRMED, CANCELLED }
    public record Booking(UUID id, UUID maidId, Slot slot, BookingType type, UUID seriesId,
                          BookingStatus status, BigDecimal amount, Instant createdAt) {
        public Booking { Objects.requireNonNull(id); Objects.requireNonNull(maidId); Objects.requireNonNull(slot); Objects.requireNonNull(type); Objects.requireNonNull(status); Objects.requireNonNull(amount); }
        public Booking cancel() {
            if (status == BookingStatus.CANCELLED) throw new IllegalStateException("Booking is already cancelled");
            return new Booking(id, maidId, slot, type, seriesId, BookingStatus.CANCELLED, amount, createdAt);
        }
    }
    public enum PaymentMethod { CARD, UPI, WALLET }
    public enum PaymentStatus { SUCCEEDED, REFUNDED }
    public record Payment(UUID id, UUID bookingId, PaymentMethod method, PaymentStatus status, BigDecimal amount, String gatewayReference, Instant createdAt) {
        public Payment refund() { return new Payment(id, bookingId, method, PaymentStatus.REFUNDED, amount, gatewayReference, createdAt); }
    }
    public record BookingCommand(BookingType type, UUID maidId, Slot slot, List<DayOfWeek> weekdays, LocalDate repeatUntil) {}

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " is required");
        return value.trim();
    }
    private static Set<String> normalized(Set<String> values) {
        if (values == null) return Set.of();
        Set<String> out = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        values.stream().filter(Objects::nonNull).map(String::trim).filter(s -> !s.isEmpty()).forEach(out::add);
        return Collections.unmodifiableSet(out);
    }
}
