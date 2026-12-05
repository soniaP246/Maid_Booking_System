package com.example.maidbooking.interfaces;

import com.example.maidbooking.domain.Booking;
import java.time.Instant;

public interface CancellationPolicy {
    boolean shouldRefund(Booking booking, Instant now);
}
