package com.example.maidbooking.service;

import com.example.maidbooking.domain.Maid;
import com.example.maidbooking.domain.Slot;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;

import com.example.maidbooking.interfaces.PricingStrategy;
@Component
@Primary
public class HourlyPricingStrategy implements PricingStrategy {
    public BigDecimal price(Maid maid, Slot slot) {
        return maid.hourlyRate().multiply(BigDecimal.valueOf(Duration.between(slot.start(), slot.end()).toMinutes()))
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }
}
