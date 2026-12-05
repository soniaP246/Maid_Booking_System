package com.example.maidbooking.service;

import com.example.maidbooking.domain.Maid;
import com.example.maidbooking.domain.Slot;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;

import com.example.maidbooking.interfaces.PricingStrategy;
@Component
public class WeekendSurchargePricingStrategy implements PricingStrategy {
    private final HourlyPricingStrategy hourlyPricing = new HourlyPricingStrategy();
    private final BigDecimal multiplier;

    public WeekendSurchargePricingStrategy() { this(new BigDecimal("1.25")); }
    public WeekendSurchargePricingStrategy(BigDecimal multiplier) {
        if (multiplier == null || multiplier.compareTo(BigDecimal.ONE) < 0) {
            throw new IllegalArgumentException("Weekend multiplier must be at least 1");
        }
        this.multiplier = multiplier;
    }

    public BigDecimal price(Maid maid, Slot slot) {
        BigDecimal base = hourlyPricing.price(maid, slot);
        DayOfWeek day = slot.start().getDayOfWeek();
        boolean weekend = day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
        return (weekend ? base.multiply(multiplier) : base).setScale(2, RoundingMode.HALF_UP);
    }
}
