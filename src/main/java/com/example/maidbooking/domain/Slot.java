package com.example.maidbooking.domain;

import java.time.LocalDateTime;

public record Slot(LocalDateTime start, LocalDateTime end) {
    public Slot {
        if (start == null || end == null || !end.isAfter(start)) {
            throw new IllegalArgumentException("Slot end must be after start");
        }
    }

    public boolean overlaps(Slot other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }

    public boolean containedBy(Slot other) {
        return !start.isBefore(other.start) && !end.isAfter(other.end);
    }
}
