package com.example.maidbooking.api;

import com.example.maidbooking.domain.Domain.*;
import com.example.maidbooking.service.BookingServices.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ApiController {
    private final MaidService maids; private final BookingService bookings; private final PaymentService payments; private final CancellationPolicy cancellationPolicy;
    public ApiController(MaidService maids, BookingService bookings, PaymentService payments, CancellationPolicy cancellationPolicy) { this.maids=maids; this.bookings=bookings; this.payments=payments; this.cancellationPolicy=cancellationPolicy; }

    public record WindowRequest(@NotNull LocalDateTime start, @NotNull LocalDateTime end) {}
    public record MaidRequest(@NotBlank String name, @NotBlank String locality, String gender, Set<String> skills,
            @NotEmpty Set<String> services, @NotNull @DecimalMin("0.0") BigDecimal hourlyRate,
            @DecimalMin("0.0") @DecimalMax("5.0") double rating, List<@Valid WindowRequest> availability) {}
    public record SlotRequest(@NotNull LocalDateTime start, @NotNull LocalDateTime end) {}
    public record BookingRequest(@NotNull BookingType type, UUID maidId, @Valid SlotRequest slot,
            String locality, String service, Integer durationMinutes, List<DayOfWeek> weekdays, LocalDate repeatUntil) {}
    public record PaymentRequest(@NotNull PaymentMethod method) {}
    public record CancelRequest(boolean entireSeries) {}

    @PostMapping("/maids") @ResponseStatus(HttpStatus.CREATED)
    public Maid onboard(@Valid @RequestBody MaidRequest r) {
        List<AvailabilityWindow> availability = r.availability() == null ? List.of() : r.availability().stream().map(w -> new AvailabilityWindow(new Slot(w.start(), w.end()))).toList();
        return maids.onboard(r.name(), r.locality(), r.gender(), r.skills(), r.services(), r.hourlyRate(), r.rating(), availability);
    }
    @GetMapping("/maids") public List<Maid> discover(@RequestParam(required=false) String locality, @RequestParam(required=false) String service,
            @RequestParam(required=false) LocalDateTime start, @RequestParam(required=false) LocalDateTime end,
            @RequestParam(required=false) Double minRating, @RequestParam(required=false) BigDecimal maxRate,
            @RequestParam(required=false) Set<String> skills, @RequestParam(required=false) String gender) {
        if ((start == null) != (end == null)) throw new IllegalArgumentException("start and end must be supplied together");
        Slot slot = start == null ? null : new Slot(start,end);
        return maids.discover(new MaidSearchCriteria(locality, service, slot, minRating, maxRate, skills, gender));
    }
    @PostMapping("/bookings") @ResponseStatus(HttpStatus.CREATED)
    public List<Booking> create(@Valid @RequestBody BookingRequest r) {
        Slot slot = r.slot() == null ? null : new Slot(r.slot().start(), r.slot().end());
        if (r.type() == BookingType.INSTANT) {
            int duration = r.durationMinutes() == null ? 60 : r.durationMinutes();
            return bookings.createInstant(r.maidId(), r.locality(), r.service(), duration, slot);
        }
        if (r.maidId() == null) throw new IllegalArgumentException("maidId is required for scheduled and recurring bookings");
        if (slot == null) throw new IllegalArgumentException("slot is required for scheduled and recurring bookings");
        return bookings.create(new BookingCommand(r.type(), r.maidId(), slot, r.weekdays(), r.repeatUntil()));
    }
    @GetMapping("/bookings") public List<Booking> bookings() { return bookings.all(); }
    @PostMapping("/bookings/{id}/payments") @ResponseStatus(HttpStatus.CREATED)
    public Payment pay(@PathVariable UUID id, @Valid @RequestBody PaymentRequest r) { return payments.pay(id, r.method()); }
    @GetMapping("/payments") public List<Payment> payments() { return payments.all(); }
    @PostMapping("/bookings/{id}/cancellation")
    public Booking cancel(@PathVariable UUID id, @RequestBody(required=false) CancelRequest r) {
        return bookings.cancel(id, r != null && r.entireSeries(), cancellationPolicy, payments);
    }
}
