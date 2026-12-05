package com.example.maidbooking.repository.memory;

import com.example.maidbooking.domain.Booking;
import com.example.maidbooking.repository.BookingRepository;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryBookingRepository implements BookingRepository {
    private final Map<UUID, Booking> data = new ConcurrentHashMap<>();
    public Booking save(Booking booking) { data.put(booking.id(), booking); return booking; }
    public Optional<Booking> findById(UUID id) { return Optional.ofNullable(data.get(id)); }
    public List<Booking> findAll() { return List.copyOf(data.values()); }
}
