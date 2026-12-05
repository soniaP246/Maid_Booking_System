package com.example.maidbooking.service;

import com.example.maidbooking.domain.*;
import com.example.maidbooking.interfaces.*;
import com.example.maidbooking.repository.MaidRepository;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.*;

@Service
public class MaidService {
    private final MaidRepository maids;
    private final List<MaidSearchFilter> filters;

    public MaidService(MaidRepository maids, List<MaidSearchFilter> filters) {
        this.maids = maids;
        this.filters = List.copyOf(filters);
    }

    public Maid onboard(String name, String locality, String gender, Set<String> skills, Set<String> services,
                        BigDecimal hourlyRate, double rating, List<AvailabilityWindow> availability) {
        return maids.save(new Maid(UUID.randomUUID(), name, locality, gender, skills, services, hourlyRate, rating, availability));
    }

    public List<Maid> discover(MaidSearchCriteria criteria) {
        return maids.findAll().stream().filter(maid -> filters.stream().allMatch(filter -> filter.matches(maid, criteria)))
                .sorted(Comparator.comparing(Maid::hourlyRate).thenComparing(Comparator.comparingDouble(Maid::rating).reversed())).toList();
    }

    public Maid get(UUID id) {
        return maids.findById(id).orElseThrow(() -> new NoSuchElementException("Maid not found"));
    }
}
