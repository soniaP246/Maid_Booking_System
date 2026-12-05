package com.example.maidbooking.domain;

import java.util.Objects;

public record AvailabilityWindow(Slot slot) {
    public AvailabilityWindow {
        Objects.requireNonNull(slot, "slot is required");
    }
}
