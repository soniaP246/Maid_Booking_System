package com.example.maidbooking.repository;

import com.example.maidbooking.domain.Payment;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository {
    Payment save(Payment payment);
    Optional<Payment> findByBookingId(UUID bookingId);
    List<Payment> findAll();
}
