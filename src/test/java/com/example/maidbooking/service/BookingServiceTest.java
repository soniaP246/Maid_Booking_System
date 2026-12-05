package com.example.maidbooking.service;

import com.example.maidbooking.domain.*;
import com.example.maidbooking.interfaces.*;
import com.example.maidbooking.repository.memory.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class BookingServiceTest {
    private final InMemoryMaidRepository maidRepo = new InMemoryMaidRepository();
    private final InMemoryBookingRepository bookingRepo = new InMemoryBookingRepository();
    private final InMemoryPaymentRepository paymentRepo = new InMemoryPaymentRepository();
    private final List<MaidSearchFilter> filters = List.of(new MaidSearchFilters.Locality(), new MaidSearchFilters.ServiceType(), new MaidSearchFilters.Rating(), new MaidSearchFilters.Price(), new MaidSearchFilters.Skills(), new MaidSearchFilters.Gender(), new MaidSearchFilters.Availability(bookingRepo));
    private final MaidService maidService = new MaidService(maidRepo, filters);
    private final PaymentService paymentService = new PaymentService(bookingRepo, paymentRepo, List.of(new MockPaymentProcessors.Card(), new MockPaymentProcessors.Upi(), new MockPaymentProcessors.Wallet()));
    private final BookingService service = new BookingService(maidRepo, bookingRepo, maidService, List.of(new BookingStrategies.Instant(), new BookingStrategies.Scheduled(), new BookingStrategies.Recurring()), new HourlyPricingStrategy(), new TwentyFourHourRefundPolicy(), paymentService);

    private Maid maid(LocalDateTime from, LocalDateTime until) {
        return maidService.onboard("Asha", "Indiranagar", "FEMALE", Set.of("cooking", "cleaning"), Set.of("cleaning"),
                new BigDecimal("300"), 4.8, List.of(new AvailabilityWindow(new Slot(from, until))));
    }
    private BookingCommand command(BookingType type, UUID maid, LocalDateTime start, LocalDateTime end, List<DayOfWeek> days, LocalDate until) {
        return new BookingCommand(type, maid, new Slot(start,end), days, until);
    }

    @Test void discoveryRequiresFullAvailabilityAndExcludesBookedSlots() {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(9).withMinute(0).withSecond(0).withNano(0);
        Maid maid = maid(start, start.plusHours(3));
        assertEquals(1, maidService.discover(new MaidSearchCriteria("Indiranagar", "cleaning", new Slot(start, start.plusHours(2)), null, null, null, null)).size());
        service.create(command(BookingType.SCHEDULED, maid.id(), start, start.plusHours(2), null, null));
        assertTrue(maidService.discover(new MaidSearchCriteria("Indiranagar", "cleaning", new Slot(start, start.plusHours(2)), null, null, null, null)).isEmpty());
    }
    @Test void competingRequestsCannotDoubleBook() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(3).withHour(10).withMinute(0).withSecond(0).withNano(0);
        Maid maid = maid(start, start.plusHours(3));
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch gate = new CountDownLatch(1);
        Callable<Boolean> attempt = () -> { gate.await(); try { service.create(command(BookingType.SCHEDULED, maid.id(), start, start.plusHours(1), null, null)); return true; } catch (IllegalStateException e) { return false; } };
        Future<Boolean> a = pool.submit(attempt), b = pool.submit(attempt); gate.countDown();
        assertEquals(1, (a.get() ? 1 : 0) + (b.get() ? 1 : 0)); pool.shutdownNow();
        assertEquals(1, bookingRepo.findAll().size());
    }
    @Test void recurringCreatesOneBookingPerMatchingWeekday() {
        LocalDateTime start = LocalDate.now().plusDays(1).with( java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).atTime(9,0);
        Maid maid = maid(start, start.plusDays(15));
        List<Booking> result = service.create(command(BookingType.RECURRING, maid.id(), start, start.plusHours(1), List.of(DayOfWeek.MONDAY), start.toLocalDate().plusDays(14)));
        assertEquals(3, result.size()); assertEquals(result.get(0).seriesId(), result.get(2).seriesId());
    }
    @Test void paymentIsIdempotentAndRecurringOccurrencesAreChargedSeparately() {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(9).withMinute(0).withSecond(0).withNano(0);
        Maid maid = maid(start, start.plusDays(8));
        List<Booking> occurrences = service.create(command(BookingType.RECURRING, maid.id(), start, start.plusHours(1), List.of(DayOfWeek.values()), start.toLocalDate().plusDays(6)));
        Payment one = paymentService.pay(occurrences.get(0).id(), PaymentMethod.UPI);
        assertEquals(one.id(), paymentService.pay(occurrences.get(0).id(), PaymentMethod.UPI).id());
        paymentService.pay(occurrences.get(1).id(), PaymentMethod.CARD);
        assertEquals(2, paymentRepo.findAll().size());
    }
    @Test void instantBookingSelectsAnAvailableMaidWhenNoIdIsProvided() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime start = now.minusMinutes(2);
        Maid candidate = maid(start, now.plusHours(2));
        List<Booking> result = service.createInstant(null, "Indiranagar", "cleaning", 30, new Slot(start, start.plusMinutes(30)));
        assertEquals(candidate.id(), result.get(0).maidId());
        assertEquals(BookingType.INSTANT, result.get(0).type());
    }
    @Test void entireRecurringSeriesCanBeCancelled() {
        LocalDateTime start = LocalDate.now().plusDays(1).with(java.time.temporal.TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).atTime(9, 0);
        Maid maid = maid(start, start.plusDays(15));
        List<Booking> series = service.create(command(BookingType.RECURRING, maid.id(), start, start.plusHours(1), List.of(DayOfWeek.MONDAY), start.toLocalDate().plusDays(14)));
        service.cancel(series.get(0).id(), true);
        assertTrue(bookingRepo.findAll().stream().allMatch(b -> b.status() == BookingStatus.CANCELLED));
    }
    @Test void pricingStrategyIsReplaceable() {
        LocalDateTime start = LocalDateTime.now().plusDays(2).withHour(9).withMinute(0).withSecond(0).withNano(0);
        Maid maid = maid(start, start.plusHours(1));
        PricingStrategy fixedPrice = (ignoredMaid, ignoredSlot) -> new BigDecimal("42.00");
        BookingService customPricing = new BookingService(maidRepo, bookingRepo, maidService,
                List.of(new BookingStrategies.Instant(), new BookingStrategies.Scheduled(), new BookingStrategies.Recurring()), fixedPrice, new TwentyFourHourRefundPolicy(), paymentService);
        Booking booking = customPricing.create(command(BookingType.SCHEDULED, maid.id(), start, start.plusHours(1), null, null)).get(0);
        assertEquals(new BigDecimal("42.00"), booking.amount());
    }

    @Test void weekendPricingCanBePluggedInWithoutChangingBookingService() {
        LocalDateTime saturday = LocalDate.now().with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.SATURDAY)).atTime(9, 0);
        Maid maid = maid(saturday, saturday.plusHours(2));
        BigDecimal charge = new WeekendSurchargePricingStrategy(new BigDecimal("1.25"))
                .price(maid, new Slot(saturday, saturday.plusHours(1)));
        assertEquals(new BigDecimal("375.00"), charge);
    }

    @Test void cancellationReleasesSlotAndRefundsFarFuturePayment() {
        LocalDateTime start = LocalDateTime.now().plusDays(5).withHour(11).withMinute(0).withSecond(0).withNano(0);
        Maid maid = maid(start, start.plusHours(2));
        Booking booking = service.create(command(BookingType.SCHEDULED, maid.id(), start, start.plusHours(1), null, null)).get(0);
        Payment paid = paymentService.pay(booking.id(), PaymentMethod.WALLET);
        Booking cancelled = service.cancel(booking.id(), false);
        assertEquals(BookingStatus.CANCELLED, cancelled.status());
        assertEquals(PaymentStatus.REFUNDED, paymentRepo.findByBookingId(booking.id()).orElseThrow().status());
        assertEquals(1, maidService.discover(new MaidSearchCriteria("Indiranagar", "cleaning", booking.slot(), null, null, null, null)).size());
    }
}
