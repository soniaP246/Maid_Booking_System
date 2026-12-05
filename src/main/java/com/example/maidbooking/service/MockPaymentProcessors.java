package com.example.maidbooking.service;

import com.example.maidbooking.domain.PaymentMethod;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.UUID;

import com.example.maidbooking.interfaces.PaymentProcessor;
public final class MockPaymentProcessors {
    private MockPaymentProcessors() {}

    public abstract static class Base implements PaymentProcessor {
        public String charge(BigDecimal amount, UUID bookingId) {
            return "mock-" + method().name().toLowerCase(Locale.ROOT) + "-" + bookingId;
        }
        public void refund(String gatewayReference) { /* Mock gateway has no external side effect. */ }
    }
    @Component public static class Card extends Base { public PaymentMethod method() { return PaymentMethod.CARD; } }
    @Component public static class Upi extends Base { public PaymentMethod method() { return PaymentMethod.UPI; } }
    @Component public static class Wallet extends Base { public PaymentMethod method() { return PaymentMethod.WALLET; } }
}
