package com.example.maidbooking.repository.memory;

import com.example.maidbooking.domain.Payment;
import com.example.maidbooking.repository.PaymentRepository;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryPaymentRepository implements PaymentRepository {
    private final Map<UUID, Payment> data = new ConcurrentHashMap<>();

    public synchronized Payment save(Payment payment) {
        Payment existing = findByBookingId(payment.bookingId()).orElse(null);
        if (existing != null && !existing.id().equals(payment.id())) return existing;
        data.put(payment.id(), payment);
        return payment;
    }

    public Optional<Payment> findByBookingId(UUID bookingId) {
        return data.values().stream().filter(payment -> payment.bookingId().equals(bookingId)).findFirst();
    }

    public List<Payment> findAll() { return List.copyOf(data.values()); }
}
