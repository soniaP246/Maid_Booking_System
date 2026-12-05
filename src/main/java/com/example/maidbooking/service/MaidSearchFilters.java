package com.example.maidbooking.service;

import com.example.maidbooking.domain.*;
import com.example.maidbooking.interfaces.*;
import com.example.maidbooking.repository.BookingRepository;
import org.springframework.stereotype.Component;

public final class MaidSearchFilters {
    private MaidSearchFilters() {}

    @Component public static class Locality implements MaidSearchFilter {
        public boolean matches(Maid maid, MaidSearchCriteria criteria) {
            return criteria.locality() == null || maid.locality().equalsIgnoreCase(criteria.locality());
        }
    }
    @Component public static class ServiceType implements MaidSearchFilter {
        public boolean matches(Maid maid, MaidSearchCriteria criteria) {
            return criteria.service() == null || maid.services().contains(criteria.service());
        }
    }
    @Component public static class Rating implements MaidSearchFilter {
        public boolean matches(Maid maid, MaidSearchCriteria criteria) {
            return criteria.minRating() == null || maid.rating() >= criteria.minRating();
        }
    }
    @Component public static class Price implements MaidSearchFilter {
        public boolean matches(Maid maid, MaidSearchCriteria criteria) {
            return criteria.maxRate() == null || maid.hourlyRate().compareTo(criteria.maxRate()) <= 0;
        }
    }
    @Component public static class Skills implements MaidSearchFilter {
        public boolean matches(Maid maid, MaidSearchCriteria criteria) {
            return criteria.skills() == null || maid.skills().containsAll(criteria.skills());
        }
    }
    @Component public static class Gender implements MaidSearchFilter {
        public boolean matches(Maid maid, MaidSearchCriteria criteria) {
            return criteria.gender() == null || maid.gender().equalsIgnoreCase(criteria.gender());
        }
    }
    @Component public static class Availability implements MaidSearchFilter {
        private final BookingRepository bookings;
        public Availability(BookingRepository bookings) { this.bookings = bookings; }
        public boolean matches(Maid maid, MaidSearchCriteria criteria) {
            if (criteria.slot() == null) return true;
            return maid.availability().stream().anyMatch(window -> criteria.slot().containedBy(window.slot())) &&
                    bookings.findAll().stream().noneMatch(booking -> booking.maidId().equals(maid.id())
                            && booking.status() == BookingStatus.CONFIRMED && booking.slot().overlaps(criteria.slot()));
        }
    }
}
