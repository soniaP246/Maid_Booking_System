package com.example.maidbooking.service;

import com.example.maidbooking.domain.*;
import com.example.maidbooking.interfaces.*;
import com.example.maidbooking.repository.BookingRepository;
import com.example.maidbooking.repository.PaymentRepository;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class PaymentService {
    private final BookingRepository bookings;
    private final PaymentRepository payments;
    private final Map<PaymentMethod, PaymentProcessor> processors;

    public PaymentService(BookingRepository bookings, PaymentRepository payments, List<PaymentProcessor> processors) {
        this.bookings = bookings;
        this.payments = payments;
        Map<PaymentMethod, PaymentProcessor> byMethod = new EnumMap<>(PaymentMethod.class);
        processors.forEach(processor -> {
            if (byMethod.put(processor.method(), processor) != null) {
                throw new IllegalStateException("Duplicate payment processor: " + processor.method());
            }
        });
        this.processors = Map.copyOf(byMethod);
    }

    public synchronized Payment pay(UUID bookingId, PaymentMethod method) {
        if (method == null) throw new IllegalArgumentException("Payment method is required");
        Payment existing = payments.findByBookingId(bookingId).orElse(null);
        if (existing != null) return existing;
        Booking booking = bookings.findById(bookingId).orElseThrow(() -> new NoSuchElementException("Booking not found"));
        if (booking.status() != BookingStatus.CONFIRMED) throw new IllegalStateException("Cannot pay for a cancelled booking");
        PaymentProcessor processor = Optional.ofNullable(processors.get(method))
                .orElseThrow(() -> new IllegalArgumentException("Unsupported payment method: " + method));
        String reference = processor.charge(booking.amount(), bookingId);
        return payments.save(new Payment(UUID.randomUUID(), bookingId, method, PaymentStatus.SUCCEEDED,
                booking.amount(), reference, java.time.Instant.now()));
    }

    public synchronized Optional<Payment> refundForBooking(UUID bookingId) {
        return payments.findByBookingId(bookingId).map(payment -> {
            if (payment.status() != PaymentStatus.SUCCEEDED) return payment;
            PaymentProcessor processor = processors.get(payment.method());
            if (processor == null) throw new IllegalStateException("No refund processor for method: " + payment.method());
            processor.refund(payment.gatewayReference());
            return payments.save(payment.refund());
        });
    }

    public List<Payment> all() { return payments.findAll(); }
}
