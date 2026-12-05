package com.example.maidbooking.interfaces;

import com.example.maidbooking.domain.PaymentMethod;
import java.math.BigDecimal;
import java.util.UUID;

public interface PaymentProcessor {
    PaymentMethod method();
    String charge(BigDecimal amount, UUID bookingId);
    void refund(String gatewayReference);
}
