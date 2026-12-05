# Maid Booking Service

A small Spring Boot REST backend for maid discovery, onboarding, bookings, payments, and cancellation. It targets Java 17 and uses in-memory repositories so the service starts without a database.

## Run

```bash
mvn test
mvn spring-boot:run
```

The API listens on `http://localhost:8080`. Data is held in memory and resets when the process stops.

## API documentation

With the application running, open `http://localhost:8080/swagger-ui.html` for interactive API documentation. The OpenAPI JSON is at `http://localhost:8080/v3/api-docs`.

## Example flow

Onboard a maid with a date/time availability window (ISO local date-times):

```bash
curl -X POST http://localhost:8080/api/maids -H 'Content-Type: application/json' -d '{
  "name":"Asha","locality":"Indiranagar","gender":"FEMALE",
  "skills":["cleaning","cooking"],"services":["cleaning"],"hourlyRate":300,"rating":4.8,
  "availability":[{"start":"2027-01-12T09:00:00","end":"2027-01-12T13:00:00"}]
}'
```

Search a full slot, then use the returned maid `id` to create a booking:

```bash
curl 'http://localhost:8080/api/maids?locality=Indiranagar&service=cleaning&start=2027-01-12T09:00:00&end=2027-01-12T11:00:00&minRating=4.5'
curl -X POST http://localhost:8080/api/bookings -H 'Content-Type: application/json' -d '{
  "type":"SCHEDULED","maidId":"<maid-id>","slot":{"start":"2027-01-12T09:00:00","end":"2027-01-12T11:00:00"}
}'
```

Create an instant booking without a maid ID to select the lowest-priced available maid matching the locality and service. If a maid ID is supplied, that maid is tried directly. Omit the slot to use the current time and `durationMinutes` (defaults to 60):

```bash
curl -X POST http://localhost:8080/api/bookings -H 'Content-Type: application/json' -d '{
  "type":"INSTANT","locality":"Indiranagar","service":"cleaning","durationMinutes":60
}'
```

Create recurring weekly occurrences with one request; each generated occurrence is a separately payable/cancellable booking in a shared series:

```bash
curl -X POST http://localhost:8080/api/bookings -H 'Content-Type: application/json' -d '{
  "type":"RECURRING","maidId":"<maid-id>","slot":{"start":"2027-01-12T09:00:00","end":"2027-01-12T10:00:00"},
  "weekdays":["MONDAY","WEDNESDAY"],"repeatUntil":"2027-02-12"
}'
```

Pay one occurrence, or retry the same request safely; repeated payment requests return the original payment:

```bash
curl -X POST http://localhost:8080/api/bookings/<booking-id>/payments -H 'Content-Type: application/json' -d '{"method":"UPI"}'
```

Cancel one occurrence with `{}` or an entire series with `{"entireSeries":true}`:

```bash
curl -X POST http://localhost:8080/api/bookings/<booking-id>/cancellation -H 'Content-Type: application/json' -d '{"entireSeries":true}'
```

## Design and assumptions

- Each domain concept has its own top-level type under `domain` (`Maid`, `Booking`, `Payment`, `Slot`, and supporting enums/value objects). REST validation and exception mapping live in `api`; booking, payment, refund, and onboarding rules are in `service`.
- Repository interfaces isolate in-memory `ConcurrentHashMap` implementations. Booking creation is synchronized in the service to make availability check plus reservation atomic within one application process.
- Maid discovery filters implement a `MaidSearchFilter` extension point; add a filter implementation to support a new search criterion. Extension interfaces live in the top-level `interfaces` package; booking types use `BookingStrategy`, payment methods use `PaymentProcessor`, search filters use `MaidSearchFilter`, and prices use `PricingStrategy`. The standard hourly strategy is active by default; `WeekendSurchargePricingStrategy` is an example alternative.
- Maid availability is expressed as absolute date/time windows. Search returns only maids whose window contains the complete requested slot and who have no confirmed overlap.
- Scheduled and recurring requests require the caller to provide an occurrence slot. Instant bookings default to the current time and a 60-minute duration; callers can provide a maid ID or let the service select the lowest-priced matching maid. Pricing is hourly rate prorated by minutes, rounded to cents.
- Each recurring occurrence is charged independently. CARD, UPI, and WALLET each use a mock `PaymentProcessor`; payment is idempotent by booking ID. OpenAPI docs are available at `/swagger-ui.html` and `/v3/api-docs`.
- Cancellation refunds a paid occurrence only when it starts more than 24 hours after cancellation. The policy and gateway are replaceable interfaces.
- Errors return JSON with HTTP 400 for invalid input, 404 for missing records, and 409 for unavailable/conflicting or invalid-state operations.

## Limitations and next steps

The in-memory repositories and synchronized reservation are single-process only; a database transaction or distributed lock is needed for multiple instances. Availability windows are fixed timestamps rather than recurring weekly working hours, and timestamps are local without an explicit customer timezone. The standard hourly pricing strategy is active; weekend pricing is included as an optional strategy example. Payment/refund results are mock state changes. With more time, I would add persistent storage, timezone-aware inputs, and HTTP-level integration tests.
