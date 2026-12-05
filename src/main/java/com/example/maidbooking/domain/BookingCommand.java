package com.example.maidbooking.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record BookingCommand(BookingType type, UUID maidId, Slot slot,
                             List<DayOfWeek> weekdays, LocalDate repeatUntil) {
    public BookingCommand {
        weekdays = weekdays == null ? null : List.copyOf(weekdays);
    }
}
