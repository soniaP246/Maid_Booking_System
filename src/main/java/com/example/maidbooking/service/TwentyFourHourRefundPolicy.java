package com.example.maidbooking.service;

import com.example.maidbooking.domain.Booking;
import org.springframework.stereotype.Component;
import java.time.*;

import com.example.maidbooking.interfaces.CancellationPolicy;
@Component
public class TwentyFourHourRefundPolicy implements CancellationPolicy {
    public boolean shouldRefund(Booking booking, Instant now) {
        return booking.slot().start().isAfter(LocalDateTime.ofInstant(now.plus(Duration.ofHours(24)), ZoneId.systemDefault()));
    }
}
