package com.example.maidbooking.service;

import com.example.maidbooking.domain.*;
import com.example.maidbooking.interfaces.*;
import org.springframework.stereotype.Component;
import java.time.*;
import java.util.*;

public final class BookingStrategies {
    private BookingStrategies() {}

    @Component public static class Instant implements BookingStrategy {
        public BookingType type() { return BookingType.INSTANT; }
        public List<Slot> createSlots(BookingCommand command) {
            if (command.slot() == null) throw new IllegalArgumentException("Instant booking requires a slot");
            LocalDateTime now = LocalDateTime.now();
            if (command.slot().start().isBefore(now.minusMinutes(5)) || command.slot().start().isAfter(now.plusMinutes(5))) {
                throw new IllegalArgumentException("Instant booking must start within five minutes of now");
            }
            return List.of(command.slot());
        }
    }
    @Component public static class Scheduled implements BookingStrategy {
        public BookingType type() { return BookingType.SCHEDULED; }
        public List<Slot> createSlots(BookingCommand command) {
            if (command.slot() == null || !command.slot().start().isAfter(LocalDateTime.now())) {
                throw new IllegalArgumentException("Scheduled booking requires a future slot");
            }
            return List.of(command.slot());
        }
    }
    @Component public static class Recurring implements BookingStrategy {
        public BookingType type() { return BookingType.RECURRING; }
        public List<Slot> createSlots(BookingCommand command) {
            if (command.slot() == null) throw new IllegalArgumentException("Recurring booking requires a slot");
            if (command.weekdays() == null || command.weekdays().isEmpty() || command.repeatUntil() == null) {
                throw new IllegalArgumentException("Recurring bookings require weekdays and repeatUntil");
            }
            LocalDate first = command.slot().start().toLocalDate();
            if (command.repeatUntil().isBefore(first) || command.repeatUntil().isAfter(first.plusDays(90))) {
                throw new IllegalArgumentException("repeatUntil must be within 90 days of the first occurrence");
            }
            long duration = Duration.between(command.slot().start(), command.slot().end()).toMinutes();
            List<Slot> slots = new ArrayList<>();
            for (LocalDate date = first; !date.isAfter(command.repeatUntil()); date = date.plusDays(1)) {
                if (command.weekdays().contains(date.getDayOfWeek())) {
                    LocalDateTime start = LocalDateTime.of(date, command.slot().start().toLocalTime());
                    slots.add(new Slot(start, start.plusMinutes(duration)));
                }
            }
            if (slots.isEmpty()) throw new IllegalArgumentException("No matching weekdays in recurrence range");
            if (slots.stream().anyMatch(slot -> !slot.start().isAfter(LocalDateTime.now()))) {
                throw new IllegalArgumentException("Recurring bookings must start in the future");
            }
            return List.copyOf(slots);
        }
    }
}
