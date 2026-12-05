package com.example.maidbooking.repository;

import com.example.maidbooking.domain.Domain.*;
import java.util.*;

public final class Repositories {
    private Repositories() {}
    public interface MaidRepository { Maid save(Maid maid); Optional<Maid> findById(UUID id); List<Maid> findAll(); }
    public interface BookingRepository { Booking save(Booking booking); Optional<Booking> findById(UUID id); List<Booking> findAll(); }
    public interface PaymentRepository { Payment save(Payment payment); Optional<Payment> findByBookingId(UUID bookingId); List<Payment> findAll(); }
}
