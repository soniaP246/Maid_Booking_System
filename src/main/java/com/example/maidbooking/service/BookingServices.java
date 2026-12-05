package com.example.maidbooking.service;

import com.example.maidbooking.domain.Domain.*;
import com.example.maidbooking.repository.Repositories.*;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Primary;
import java.math.*;
import java.time.*;
import java.util.*;

public final class BookingServices {
    private BookingServices() {}

    public record MaidSearchCriteria(String locality, String service, Slot slot, Double minRating,
                                     BigDecimal maxRate, Set<String> skills, String gender) {}
    public interface MaidFilter { boolean matches(Maid maid, MaidSearchCriteria criteria); }
    @Service public static class LocalityFilter implements MaidFilter {
        public boolean matches(Maid m, MaidSearchCriteria c) { return c.locality() == null || m.locality().equalsIgnoreCase(c.locality()); }
    }
    @Service public static class ServiceTypeFilter implements MaidFilter {
        public boolean matches(Maid m, MaidSearchCriteria c) { return c.service() == null || m.services().contains(c.service()); }
    }
    @Service public static class RatingFilter implements MaidFilter {
        public boolean matches(Maid m, MaidSearchCriteria c) { return c.minRating() == null || m.rating() >= c.minRating(); }
    }
    @Service public static class PriceFilter implements MaidFilter {
        public boolean matches(Maid m, MaidSearchCriteria c) { return c.maxRate() == null || m.hourlyRate().compareTo(c.maxRate()) <= 0; }
    }
    @Service public static class SkillsFilter implements MaidFilter {
        public boolean matches(Maid m, MaidSearchCriteria c) { return c.skills() == null || m.skills().containsAll(c.skills()); }
    }
    @Service public static class GenderFilter implements MaidFilter {
        public boolean matches(Maid m, MaidSearchCriteria c) { return c.gender() == null || m.gender().equalsIgnoreCase(c.gender()); }
    }
    @Service public static class AvailabilityFilter implements MaidFilter {
        private final BookingRepository bookings;
        public AvailabilityFilter(BookingRepository bookings) { this.bookings = bookings; }
        public boolean matches(Maid m, MaidSearchCriteria c) {
            if (c.slot() == null) return true;
            return m.availability().stream().anyMatch(w -> c.slot().containedBy(w.slot())) &&
                    bookings.findAll().stream().noneMatch(b -> b.maidId().equals(m.id()) && b.status() == BookingStatus.CONFIRMED && b.slot().overlaps(c.slot()));
        }
    }
    @Service public static class MaidService {
        private final MaidRepository maids; private final List<MaidFilter> filters;
        public MaidService(MaidRepository maids, List<MaidFilter> filters) { this.maids = maids; this.filters = List.copyOf(filters); }
        public Maid onboard(String name, String locality, String gender, Set<String> skills, Set<String> services,
                            BigDecimal hourlyRate, double rating, List<AvailabilityWindow> availability) {
            return maids.save(new Maid(UUID.randomUUID(), name, locality, gender, skills, services, hourlyRate, rating, availability));
        }
        public List<Maid> discover(MaidSearchCriteria criteria) {
            return maids.findAll().stream().filter(m -> filters.stream().allMatch(f -> f.matches(m, criteria)))
                    .sorted(Comparator.comparing(Maid::hourlyRate).thenComparing(Comparator.comparingDouble(Maid::rating).reversed())).toList();
        }
        public Maid get(UUID id) { return maids.findById(id).orElseThrow(() -> new NoSuchElementException("Maid not found")); }
    }

    public interface BookingStrategy { BookingType type(); List<Slot> createSlots(BookingCommand command); }
    @Service public static class InstantBookingStrategy implements BookingStrategy {
        public BookingType type() { return BookingType.INSTANT; }
        public List<Slot> createSlots(BookingCommand c) {
            if (c.slot() == null) throw new IllegalArgumentException("Instant booking requires a slot");
            LocalDateTime now = LocalDateTime.now();
            if (c.slot().start().isBefore(now.minusMinutes(5)) || c.slot().start().isAfter(now.plusMinutes(5))) throw new IllegalArgumentException("Instant booking must start within five minutes of now");
            return List.of(c.slot());
        }
    }
    @Service public static class ScheduledBookingStrategy implements BookingStrategy {
        public BookingType type() { return BookingType.SCHEDULED; }
        public List<Slot> createSlots(BookingCommand c) {
            if (c.slot() == null || !c.slot().start().isAfter(LocalDateTime.now())) throw new IllegalArgumentException("Scheduled booking requires a future slot");
            return List.of(c.slot());
        }
    }
    @Service public static class RecurringBookingStrategy implements BookingStrategy {
        public BookingType type() { return BookingType.RECURRING; }
        public List<Slot> createSlots(BookingCommand c) {
            if (c.slot() == null) throw new IllegalArgumentException("Recurring booking requires a slot");
            if (c.weekdays() == null || c.weekdays().isEmpty() || c.repeatUntil() == null) throw new IllegalArgumentException("Recurring bookings require weekdays and repeatUntil");
            LocalDate first = c.slot().start().toLocalDate();
            if (c.repeatUntil().isBefore(first) || c.repeatUntil().isAfter(first.plusDays(90))) throw new IllegalArgumentException("repeatUntil must be within 90 days of the first occurrence");
            long duration = Duration.between(c.slot().start(), c.slot().end()).toMinutes();
            List<Slot> result = new ArrayList<>();
            for (LocalDate date = first; !date.isAfter(c.repeatUntil()); date = date.plusDays(1)) {
                if (c.weekdays().contains(date.getDayOfWeek())) {
                    LocalDateTime start = LocalDateTime.of(date, c.slot().start().toLocalTime());
                    result.add(new Slot(start, start.plusMinutes(duration)));
                }
            }
            if (result.isEmpty()) throw new IllegalArgumentException("No matching weekdays in recurrence range");
            if (result.stream().anyMatch(s -> !s.start().isAfter(LocalDateTime.now()))) throw new IllegalArgumentException("Recurring bookings must start in the future");
            return List.copyOf(result);
        }
    }
    public interface PricingStrategy { BigDecimal price(Maid maid, Slot slot); }
    @Service @Primary public static class HourlyPricingStrategy implements PricingStrategy {
        public BigDecimal price(Maid maid, Slot slot) {
            return maid.hourlyRate().multiply(BigDecimal.valueOf(Duration.between(slot.start(), slot.end()).toMinutes()))
                    .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        }
    }
    public static class WeekendSurchargePricingStrategy implements PricingStrategy {
        private final BigDecimal multiplier;
        public WeekendSurchargePricingStrategy(BigDecimal multiplier) {
            if (multiplier == null || multiplier.compareTo(BigDecimal.ONE) < 0) throw new IllegalArgumentException("Weekend multiplier must be at least 1");
            this.multiplier = multiplier;
        }
        public BigDecimal price(Maid maid, Slot slot) {
            BigDecimal base = new HourlyPricingStrategy().price(maid, slot);
            DayOfWeek day = slot.start().getDayOfWeek();
            return (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY ? base.multiply(multiplier) : base).setScale(2, RoundingMode.HALF_UP);
        }
    }
    @Service public static class BookingService {
        private final MaidRepository maids; private final BookingRepository bookings; private final MaidService maidService;
        private final Map<BookingType, BookingStrategy> strategies; private final PricingStrategy pricing;
        public BookingService(MaidRepository maids, BookingRepository bookings, MaidService maidService,
                              List<BookingStrategy> strategies, PricingStrategy pricing) {
            this.maids = maids; this.bookings = bookings; this.maidService = maidService; this.pricing = pricing;
            Map<BookingType, BookingStrategy> byType = new EnumMap<>(BookingType.class);
            strategies.forEach(s -> { if (byType.put(s.type(), s) != null) throw new IllegalStateException("Duplicate booking strategy: " + s.type()); });
            this.strategies = Map.copyOf(byType);
        }
        public synchronized List<Booking> create(BookingCommand command) {
            if (command == null || command.type() == null) throw new IllegalArgumentException("Booking type is required");
            BookingStrategy strategy = Optional.ofNullable(strategies.get(command.type())).orElseThrow(() -> new IllegalArgumentException("Unsupported booking type: " + command.type()));
            List<Slot> slots = strategy.createSlots(command);
            if (command.maidId() == null) throw new IllegalArgumentException("maidId is required for this booking type");
            Maid maid = maids.findById(command.maidId()).orElseThrow(() -> new NoSuchElementException("Maid not found"));
            validateAvailability(maid, slots);
            return persist(maid, command.type(), slots);
        }
        public synchronized List<Booking> createInstant(UUID maidId, String locality, String service, int durationMinutes, Slot requestedSlot) {
            if (durationMinutes < 1 || durationMinutes > 720) throw new IllegalArgumentException("durationMinutes must be between 1 and 720");
            LocalDateTime now = LocalDateTime.now();
            Slot slot = requestedSlot == null ? new Slot(now, now.plusMinutes(durationMinutes)) : requestedSlot;
            List<Slot> checkedSlots = strategies.get(BookingType.INSTANT).createSlots(new BookingCommand(BookingType.INSTANT, maidId, slot, null, null));
            slot = checkedSlots.get(0);
            List<Maid> candidates;
            if (maidId != null) candidates = List.of(maidService.get(maidId));
            else candidates = maidService.discover(new MaidSearchCriteria(locality, service, slot, null, null, null, null));
            for (Maid maid : candidates) {
                try { validateAvailability(maid, List.of(slot)); return persist(maid, BookingType.INSTANT, List.of(slot)); }
                catch (IllegalStateException unavailable) { /* A concurrent request may have taken this candidate. */ }
            }
            throw new IllegalStateException("No maid is available for the requested instant slot");
        }
        private void validateAvailability(Maid maid, List<Slot> slots) {
            for (int i = 0; i < slots.size(); i++) {
                Slot slot = slots.get(i);
                if (maid.availability().stream().noneMatch(w -> slot.containedBy(w.slot()))) throw new IllegalStateException("Maid is not available for the full slot");
                boolean busy = bookings.findAll().stream().anyMatch(b -> b.maidId().equals(maid.id()) && b.status() == BookingStatus.CONFIRMED && b.slot().overlaps(slot));
                if (busy) throw new IllegalStateException("Requested slot overlaps an existing booking");
                for (int j = 0; j < i; j++) if (slot.overlaps(slots.get(j))) throw new IllegalArgumentException("Recurring occurrences overlap each other");
            }
        }
        private List<Booking> persist(Maid maid, BookingType type, List<Slot> slots) {
            UUID series = type == BookingType.RECURRING ? UUID.randomUUID() : null;
            List<Booking> result = new ArrayList<>();
            for (Slot slot : slots) result.add(bookings.save(new Booking(UUID.randomUUID(), maid.id(), slot, type, series, BookingStatus.CONFIRMED, pricing.price(maid, slot), Instant.now())));
            return List.copyOf(result);
        }
        public synchronized Booking cancel(UUID bookingId, boolean entireSeries, CancellationPolicy policy, PaymentService payments) {
            Booking booking = bookings.findById(bookingId).orElseThrow(() -> new NoSuchElementException("Booking not found"));
            if (booking.status() != BookingStatus.CONFIRMED) throw new IllegalStateException("Booking is already cancelled");
            List<Booking> targets = entireSeries && booking.seriesId() != null
                    ? bookings.findAll().stream().filter(b -> booking.seriesId().equals(b.seriesId()) && b.status() == BookingStatus.CONFIRMED).toList()
                    : List.of(booking);
            for (Booking target : targets) {
                bookings.save(target.cancel());
                if (policy.shouldRefund(target, Instant.now())) payments.refundForBooking(target.id());
            }
            return bookings.findById(bookingId).orElseThrow();
        }
        public List<Booking> all() { return bookings.findAll(); }
    }

    public interface PaymentProcessor { PaymentMethod method(); String charge(BigDecimal amount, UUID bookingId); void refund(String gatewayReference); }
    public abstract static class MockPaymentProcessor implements PaymentProcessor {
        public String charge(BigDecimal amount, UUID bookingId) { return "mock-" + method().name().toLowerCase(Locale.ROOT) + "-" + bookingId; }
        public void refund(String gatewayReference) { /* Mock gateway has no external side effect. */ }
    }
    @Service public static class MockCardProcessor extends MockPaymentProcessor { public PaymentMethod method() { return PaymentMethod.CARD; } }
    @Service public static class MockUpiProcessor extends MockPaymentProcessor { public PaymentMethod method() { return PaymentMethod.UPI; } }
    @Service public static class MockWalletProcessor extends MockPaymentProcessor { public PaymentMethod method() { return PaymentMethod.WALLET; } }
    public interface CancellationPolicy { boolean shouldRefund(Booking booking, Instant now); }
    @Service public static class TwentyFourHourRefundPolicy implements CancellationPolicy {
        public boolean shouldRefund(Booking booking, Instant now) { return booking.slot().start().isAfter(LocalDateTime.ofInstant(now.plus(Duration.ofHours(24)), ZoneId.systemDefault())); }
    }
    @Service public static class PaymentService {
        private final BookingRepository bookings; private final PaymentRepository payments; private final Map<PaymentMethod, PaymentProcessor> processors;
        public PaymentService(BookingRepository bookings, PaymentRepository payments, List<PaymentProcessor> processors) {
            this.bookings = bookings; this.payments = payments;
            Map<PaymentMethod, PaymentProcessor> map = new EnumMap<>(PaymentMethod.class);
            processors.forEach(p -> { if (map.put(p.method(), p) != null) throw new IllegalStateException("Duplicate payment processor: " + p.method()); });
            this.processors = Map.copyOf(map);
        }
        public synchronized Payment pay(UUID bookingId, PaymentMethod method) {
            if (method == null) throw new IllegalArgumentException("Payment method is required");
            Payment existing = payments.findByBookingId(bookingId).orElse(null); if (existing != null) return existing;
            Booking booking = bookings.findById(bookingId).orElseThrow(() -> new NoSuchElementException("Booking not found"));
            if (booking.status() != BookingStatus.CONFIRMED) throw new IllegalStateException("Cannot pay for a cancelled booking");
            PaymentProcessor processor = Optional.ofNullable(processors.get(method)).orElseThrow(() -> new IllegalArgumentException("Unsupported payment method: " + method));
            String ref = processor.charge(booking.amount(), bookingId);
            return payments.save(new Payment(UUID.randomUUID(), bookingId, method, PaymentStatus.SUCCEEDED, booking.amount(), ref, Instant.now()));
        }
        public synchronized Optional<Payment> refundForBooking(UUID bookingId) {
            return payments.findByBookingId(bookingId).map(p -> {
                if (p.status() == PaymentStatus.SUCCEEDED) {
                    PaymentProcessor processor = processors.get(p.method());
                    if (processor == null) throw new IllegalStateException("No refund processor for method: " + p.method());
                    processor.refund(p.gatewayReference()); return payments.save(p.refund());
                }
                return p;
            });
        }
        public List<Payment> all() { return payments.findAll(); }
    }
}
