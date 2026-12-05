package com.example.maidbooking.domain;

import java.math.BigDecimal;
import java.util.*;

public record Maid(UUID id, String name, String locality, String gender, Set<String> skills,
                   Set<String> services, BigDecimal hourlyRate, double rating,
                   List<AvailabilityWindow> availability) {
    public Maid {
        Objects.requireNonNull(id, "id is required");
        name = required(name, "name");
        locality = required(locality, "locality");
        gender = gender == null ? "UNSPECIFIED" : gender.trim().toUpperCase(Locale.ROOT);
        skills = normalized(skills);
        services = normalized(services);
        if (hourlyRate == null || hourlyRate.signum() < 0) {
            throw new IllegalArgumentException("hourlyRate must be non-negative");
        }
        if (rating < 0 || rating > 5) {
            throw new IllegalArgumentException("rating must be between 0 and 5");
        }
        availability = availability == null ? List.of() : List.copyOf(availability);
        if (services.isEmpty()) {
            throw new IllegalArgumentException("At least one service is required");
        }
    }

    private static String required(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.trim();
    }

    private static Set<String> normalized(Set<String> values) {
        if (values == null) return Set.of();
        Set<String> result = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        values.stream().filter(Objects::nonNull).map(String::trim).filter(v -> !v.isEmpty()).forEach(result::add);
        return Collections.unmodifiableSet(result);
    }
}
