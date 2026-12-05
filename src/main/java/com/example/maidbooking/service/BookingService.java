package com.example.maidbooking.service;

import com.example.maidbooking.domain.*;
import com.example.maidbooking.interfaces.*;
import com.example.maidbooking.repository.BookingRepository;
import com.example.maidbooking.repository.MaidRepository;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
public class BookingService {
    private final MaidRepository maids;
    private final BookingRepository bookings;
    private final MaidService maidService;
    private final Map<BookingType, BookingStrategy> strategies;
    private final PricingStrategy pricing;
    private final CancellationPolicy cancellationPolicy;
    private final PaymentService payments;

    public BookingService(MaidRepository maids, BookingRepository bookings, MaidService maidService,
                          List<BookingStrategy> strategies, PricingStrategy pricing,
                          CancellationPolicy cancellationPolicy, PaymentService payments) {
        this.maids = maids;
        this.bookings = bookings;
        this.maidService = maidService;
        this.pricing = pricing;
        this.cancellationPolicy = cancellationPolicy;
        this.payments = payments;
        Map<BookingType, BookingStrategy> byType = new EnumMap<>(BookingType.class);
        strategies.forEach(strategy -> {
            if (byType.put(strategy.type(), strategy) != null) {
                throw new IllegalStateException("Duplicate booking strategy: " + strategy.type());
            }
        });
        this.strategies = Map.copyOf(byType);
    }

    public synchronized List<Booking> create(BookingCommand command) {
        if (command == null || command.type() == null) throw new IllegalArgumentException("Booking type is required");
        BookingStrategy strategy = strategyFor(command.type());
        List<Slot> slots = strategy.createSlots(command);
        if (command.maidId() == null) throw new IllegalArgumentException("maidId is required for this booking type");
        Maid maid = maids.findById(command.maidId()).orElseThrow(() -> new NoSuchElementException("Maid not found"));
        validateAvailability(maid, slots);
        return persist(maid, command.type(), slots);
    }

    public synchronized List<Booking> createInstant(UUID maidId, String locality, String service,
                                                     int durationMinutes, Slot requestedSlot) {
        if (durationMinutes < 1 || durationMinutes > 720) {
            throw new IllegalArgumentException("durationMinutes must be between 1 and 720");
        }
        LocalDateTime now = LocalDateTime.now();
        Slot requested = requestedSlot == null ? new Slot(now, now.plusMinutes(durationMinutes)) : requestedSlot;
        List<Slot> slots = strategyFor(BookingType.INSTANT)
                .createSlots(new BookingCommand(BookingType.INSTANT, maidId, requested, null, null));
        Slot slot = slots.get(0);
        List<Maid> candidates = maidId == null
                ? maidService.discover(new MaidSearchCriteria(locality, service, slot, null, null, null, null))
                : List.of(maidService.get(maidId));
        for (Maid maid : candidates) {
            try {
                validateAvailability(maid, slots);
                return persist(maid, BookingType.INSTANT, slots);
            } catch (IllegalStateException unavailable) {
                // Another request may have taken this maid while discovery was running.
            }
        }
        throw new IllegalStateException("No maid is available for the requested instant slot");
    }

    public synchronized Booking cancel(UUID bookingId, boolean entireSeries) {
        Booking booking = bookings.findById(bookingId).orElseThrow(() -> new NoSuchElementException("Booking not found"));
        if (booking.status() != BookingStatus.CONFIRMED) throw new IllegalStateException("Booking is already cancelled");
        List<Booking> targets = entireSeries && booking.seriesId() != null
                ? bookings.findAll().stream().filter(candidate -> booking.seriesId().equals(candidate.seriesId())
                        && candidate.status() == BookingStatus.CONFIRMED).toList()
                : List.of(booking);
        for (Booking target : targets) {
            bookings.save(target.cancel());
            if (cancellationPolicy.shouldRefund(target, Instant.now())) payments.refundForBooking(target.id());
        }
        return bookings.findById(bookingId).orElseThrow();
    }

    public List<Booking> all() { return bookings.findAll(); }

    private BookingStrategy strategyFor(BookingType type) {
        return Optional.ofNullable(strategies.get(type))
                .orElseThrow(() -> new IllegalArgumentException("Unsupported booking type: " + type));
    }

    private void validateAvailability(Maid maid, List<Slot> slots) {
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            if (maid.availability().stream().noneMatch(window -> slot.containedBy(window.slot()))) {
                throw new IllegalStateException("Maid is not available for the full slot");
            }
            boolean busy = bookings.findAll().stream().anyMatch(booking -> booking.maidId().equals(maid.id())
                    && booking.status() == BookingStatus.CONFIRMED && booking.slot().overlaps(slot));
            if (busy) throw new IllegalStateException("Requested slot overlaps an existing booking");
            for (int j = 0; j < i; j++) {
                if (slot.overlaps(slots.get(j))) throw new IllegalArgumentException("Recurring occurrences overlap each other");
            }
        }
    }

    private List<Booking> persist(Maid maid, BookingType type, List<Slot> slots) {
        UUID seriesId = type == BookingType.RECURRING ? UUID.randomUUID() : null;
        List<Booking> result = new ArrayList<>();
        for (Slot slot : slots) {
            BigDecimal amount = pricing.price(maid, slot);
            result.add(bookings.save(new Booking(UUID.randomUUID(), maid.id(), slot, type, seriesId,
                    BookingStatus.CONFIRMED, amount, Instant.now())));
        }
        return List.copyOf(result);
    }
}
