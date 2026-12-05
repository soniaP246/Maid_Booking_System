package com.example.maidbooking.service;

import com.example.maidbooking.domain.Slot;
import java.math.BigDecimal;
import java.util.Set;

public record MaidSearchCriteria(String locality, String service, Slot slot, Double minRating,
                                 BigDecimal maxRate, Set<String> skills, String gender) {}
