package com.example.maidbooking.interfaces;

import com.example.maidbooking.domain.Maid;
import com.example.maidbooking.domain.Slot;
import java.math.BigDecimal;

public interface PricingStrategy {
    BigDecimal price(Maid maid, Slot slot);
}
