package com.example.maidbooking.repository;

import com.example.maidbooking.domain.Domain.*;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryRepositories {
    private InMemoryRepositories() {}
    @Repository public static class Maids implements Repositories.MaidRepository {
        private final Map<UUID, Maid> data = new ConcurrentHashMap<>();
        public Maid save(Maid value) { data.put(value.id(), value); return value; }
        public Optional<Maid> findById(UUID id) { return Optional.ofNullable(data.get(id)); }
        public List<Maid> findAll() { return List.copyOf(data.values()); }
    }
    @Repository public static class Bookings implements Repositories.BookingRepository {
        private final Map<UUID, Booking> data = new ConcurrentHashMap<>();
        public Booking save(Booking value) { data.put(value.id(), value); return value; }
        public Optional<Booking> findById(UUID id) { return Optional.ofNullable(data.get(id)); }
        public List<Booking> findAll() { return List.copyOf(data.values()); }
    }
    @Repository public static class Payments implements Repositories.PaymentRepository {
        private final Map<UUID, Payment> data = new ConcurrentHashMap<>();
        public synchronized Payment save(Payment value) {
            Payment existing = findByBookingId(value.bookingId()).orElse(null);
            if (existing != null && !existing.id().equals(value.id())) return existing;
            data.put(value.id(), value); return value;
        }
        public Optional<Payment> findByBookingId(UUID id) { return data.values().stream().filter(p -> p.bookingId().equals(id)).findFirst(); }
        public List<Payment> findAll() { return List.copyOf(data.values()); }
    }
}
