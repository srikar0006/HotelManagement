# Hotel Management System

A hotel backend in plain Java 17 (domain + JDBC), with a Spring Boot 3 REST API on top and a
React + Vite frontend. Built for the *Advanced Object Oriented Programming* course: invariants,
design by contract, SOLID, design patterns, failure handling, concurrency and persistence.

**Contents:** [Features](#features) · [Requirements](#requirements) · [Build and test](#build-and-test) ·
[Run](#run) · [REST endpoints](#rest-endpoints) · [Architecture](#architecture)

## Features

Where a feature has no screen in the frontend yet, it says so: **(API only)** means you can use it
through the REST API / Postman, and **(backend only)** means it exists in the Java code and tests but
has no REST endpoint yet.

### Rooms

- **36 rooms on 5 floors.** 12 SINGLE, 18 DOUBLE and 6 SUITE (see [Run](#run) for the numbers).
- **Room numbers** have 3 digits, the first digit is the floor (1–9), and every number is unique.
  The database has a `UNIQUE` constraint too.
- **Room types:**

  | Type   | Base rate / night | Price includes | Sleeps at most | Extra bed |
  |--------|-------------------|----------------|----------------|-----------|
  | SINGLE | ₹2,500            | 1 guest        | 2              | no        |
  | DOUBLE | ₹4,000            | 2 guests       | 3              | yes (+1)  |
  | SUITE  | ₹9,000            | 2 guests       | 4              | yes (+1)  |

- **Amenities:** Wi-Fi, air conditioning, TV, minibar, balcony, sea view, bathtub, kitchenette.
  You can search by amenity.
- **Room status state machine:** AVAILABLE ⇄ OCCUPIED → DIRTY → CLEANING → AVAILABLE, and
  AVAILABLE ⇄ MAINTENANCE. Only an AVAILABLE room can be checked into.
- **Planned maintenance blocks** keep a room out of searches for a date range. Blocks may not
  overlap. *(backend only)*

### Guests

- **Registration** needs a name, email (unique, stored in lower case), Indian mobile number
  (normalised to `+91…`), date of birth and an ID proof.
- **Age:** a guest must be **at least 18** on the day they register.
- **ID proof types** are Aadhaar (12 digits), passport (letter + 7 digits), driving licence and
  voter ID, each format-checked. The number is masked everywhere it is shown, e.g. `AADHAAR ********9012`.
- **Loyalty tiers** are NONE → SILVER → GOLD → PLATINUM, and a tier can only go **up**.
- **Blacklisted guests** (with a reason) cannot book.

### Booking

- **Search free rooms** by dates, number of guests, room type (or any) and extra bed.
- **Price quote** shows the full breakdown before booking: every night, surcharges, discount, GST,
  total and the deposit.
- **Stay rules:** 1–30 nights, check-in not in the past and at most 365 days ahead.
- **Occupancy:** at least 1 adult, with children's ages 0–17. Adults + children may not exceed the
  room's limit (+1 with an extra bed).
- **Booking takes a 30% deposit.** The room is first held for **10 minutes**. If the deposit is paid,
  the booking becomes CONFIRMED. If the payment fails, the hold is released at once (compensation)
  and the room is free again.
- **No double booking.** Two active bookings for the same room never overlap. This is checked by the
  allocator, re-checked by `BookingService` under a per-room lock, and proven with a 100-thread test.
  Back-to-back stays (one checks out the day the other checks in) are fine.
- **Safe "Book" button.** Every booking request carries an `Idempotency-Key`: sending the same
  request twice returns the same booking and never charges twice.
- **Room choice:** the cheapest suitable room is chosen. If the requested type is sold out, the guest
  gets a **free upgrade** to the next type at the price of the type they asked for.
- **Booking status state machine:** PENDING → CONFIRMED → CHECKED_IN → CHECKED_OUT;
  PENDING/CONFIRMED → CANCELLED; CONFIRMED → NO_SHOW. Nothing ever leaves CHECKED_OUT,
  CANCELLED or NO_SHOW. The API returns the `allowedActions` for each booking, and the UI enables
  only those buttons.
- **Check-in** is allowed only during the stay, and only into a clean (AVAILABLE) room.
- **Check-out** is allowed only when the balance is ₹0. It makes the room DIRTY and issues the final invoice.
- **No-show** can be marked from the day after the check-in date. The deposit is kept. This is
  manager only, and also done automatically by a background job.
- **Change dates:** the guest keeps the same room if it is still free, otherwise gets another of the
  same type. The booking is re-priced. *(API only)*

### Pricing

Prices are worked out **per room, per night**. Surcharges are Decorators wrapped in this order:

| Rule | Effect | When |
|------|--------|------|
| Base rate | ₹2,500 / ₹4,000 / ₹9,000 | every night |
| Peak season | **+35%** | 20 Dec–4 Jan and May (see `HotelApp.defaultCalendar`) |
| Weekend | **+20%** | Friday and Saturday **nights** |
| Busy hotel | **+15%** | when more than 80% of rooms are booked that night |
| Festival | **fixed premium** | Christmas +₹1,500, New Year's Eve +₹2,500, Republic Day / Independence Day +₹1,000 |
| Extra guest | **+₹800 / night** | each paying guest above the room's base occupancy |

- **Percentages compound,** and the festival premium is added last, so it is never multiplied.
  `DecoratorOrderTest` shows why the order matters.
- **Children under 6 stay free:** they don't count as extra guests.
- **Example:** a SUITE on Fri 25 Dec 2026 costs ₹9,000 → +35% peak = ₹12,150 → +20% weekend =
  ₹14,580 → +₹1,500 Christmas = **₹16,080**.

### Discounts

Only the **single best percentage discount** is used (they never add up), plus at most **one coupon**:

| Discount | Amount | When it applies |
|----------|--------|-----------------|
| Early bird | 10% | booked **30 or more days** before check-in |
| Last minute | 15% | check-in (14:00) is **less than 24 hours** away **and** the hotel is **less than 50% full**. This fills rooms that would otherwise stay empty. |
| Long stay | 10% | **7 or more nights** |
| Loyalty | 5% / 10% / 15% | SILVER / GOLD / PLATINUM guests |
| Coupon | fixed ₹ amount | valid code, not expired, minimum spend reached, **once per guest** |

- **Limits:** the discount never exceeds the subtotal, and the price before tax never drops below
  **50% of the base price**. If it would, the coupon is reduced first.
- **Demo coupons:** `WELCOME500` (₹500 off, min ₹3,000) and `FESTIVE1000` (₹1,000 off, min ₹10,000).

### Tax (GST)

- **Slabs:** decided **per night** on that night's price after discount. Up to ₹7,500 is taxed at
  **12%**, above that at **18%**.
- **Spreading the discount:** a stay's discount is shared between its nights in proportion to their
  price, using whole paise only, so the shares always add up exactly.

### Billing and payments

- **Money** is stored as whole **paise** (`long`), never as `double`, and percentages round half up.
  The API sends both forms, e.g. `{"paise": 123450, "formatted": "₹1,234.50"}`.
- **Folio:** each booking has a running bill of room, GST and service charges, with payments and
  refunds. The amount paid can never exceed the bill.
- **Split payments,** e.g. ₹3,000 UPI + ₹2,000 card, must add up exactly. If one part fails, the
  parts already charged are refunded (all or nothing).
- **Payment methods:** card, UPI, net banking, wallet, cash.
- **Retries:** a payment with no clear answer (timeout) is retried up to **3 times** with exponential
  backoff (100 ms, 200 ms, 400 ms + random jitter), always with the **same idempotency key**.
  `PaymentChaosTest` runs 1,000 bookings at 30% failure with zero double charges.
- **Circuit breaker:** after 5 failures in a row the payment provider is not called for 30 seconds
  (payments fail fast). After that, calls are tried again; one success closes the breaker, and one
  failure opens it for another 30 seconds.
- **Invoice** is issued at check-out and can never change after that.
- **Credit notes** correct a final invoice. Together they can never exceed the invoice total.
  *(backend only)*
- **Payment providers:** `FakePaymentGateway` is used for demos and tests (it can simulate failures).
  `RazorpayAdapter` is a stub that shows where a real provider would plug in.

### Cancellation and refunds

| Rate plan | Cancelled more than 48 h before check-in | 24–48 h before | Less than 24 h before |
|-----------|-----------|--------------|-------------|
| Flexible | 100% refund | 50% refund | no refund |
| Non-refundable | no refund | no refund | no refund |

The refund is a percentage of what was actually **paid** and is sent back through the payment gateway.

### Room services

Services can be ordered only while the guest is **checked in**, 1–20 at a time, and go straight onto the bill:

| Service | Price |
|---------|-------|
| Room service meal | ₹450 |
| Breakfast buffet | ₹600 |
| Laundry (per bag) | ₹300 |
| Minibar item | ₹200 |
| Spa session | ₹2,500 |
| Airport pickup | ₹1,200 |

### Housekeeping

- **Tasks:** every check-out automatically creates a cleaning task (via the `CheckedOut` event).
- **Flow:** a housekeeper **starts** a task (room → CLEANING) and **completes** it (room → AVAILABLE).
  A room has at most one open task.

### Reviews *(backend only)*

- **Rules:** one review per booking, only after check-out, rated 1–5 stars, comment up to 1,000
  characters. The average rating is available.

### Waitlist *(backend only)*

- **Joining:** guests can wait for sold-out dates and room types, at most once per request.
- **Offers:** when a booking is cancelled or marked no-show, the **first** matching guest in the queue
  is told the room is free (`WaitlistSlotOpened`) and leaves the queue.

### Staff, roles and security

- **Login** gives a token valid for 12 hours. Passwords are stored as salted SHA-256 hashes.
- **Permissions** are checked by the `SecuredBookingService` Proxy (and `StaffGuard` in the API)
  before anything happens. Refused attempts are logged too.

| Permission | Receptionist | Housekeeper | Manager |
|------------|:---:|:---:|:---:|
| search rooms, quotes, view bookings and guests | ✔ | | ✔ |
| book, change dates, cancel | ✔ | | ✔ |
| check in / check out, take payment, order services | ✔ | | ✔ |
| register guests | ✔ | | ✔ |
| mark no-show | | | ✔ |
| housekeeping tasks | | ✔ | ✔ |
| reports | | | ✔ |
| room board, dashboard | ✔ | ✔ | ✔ |

### Notifications and audit

- **Events:** important moments are published as events: `BookingConfirmed`, `BookingCancelled`,
  `CheckedOut`, `NoShowMarked`, `RoomReleased` and `WaitlistSlotOpened`.
- **Listeners:** the **email** and **SMS** notifiers (printed to the console in this demo),
  housekeeping, the waitlist and the audit log.
- **Failing listeners:** if one listener fails (e.g. the email server is down), the booking still
  succeeds and the other listeners still run.
- **Audit log:** an append-only record of who did what and when, covering every staff action, every
  refused action and every event.

### Reports (manager)

- **Occupancy %:** room-nights sold ÷ room-nights available.
- **Room revenue** before tax, per room type.
- **ADR** (average daily rate): revenue ÷ room-nights sold.
- **RevPAR** (revenue per available room): revenue ÷ room-nights available.
- **Daily occupancy** for a chart.
- **What counts:** a booking's revenue is spread over its nights, so a report for part of a stay only
  counts the nights inside the period. Cancelled and no-show bookings don't count.

### Background jobs

| Job | Runs every | What it does |
|-----|-----------|--------------|
| `HoldExpiryJob` | 30 s | cancels PENDING bookings whose 10-minute hold ran out |
| `NoShowJob` | 1 h | marks CONFIRMED bookings whose check-in day is over as NO_SHOW |
| `OutboxPublisherJob` | 2 s (database mode) | sends events waiting in the outbox |

A job that throws an error keeps running next time; it is not silently stopped.

### Storage and reliability

- **Two storage modes,** switched with one setting: **in-memory** (default, data lost on restart) or
  an **H2 database** file (`hotel.storage=jdbc`). The domain code is the same for both.
- **Optimistic locking:** if two people change the same booking at once, the second save is refused
  ("changed by someone else") instead of silently overwriting the first.
- **Transactional outbox:** events are saved in the same database transaction as the booking, so an
  event is never lost and never sent for a change that was rolled back.
- **Per-room locks:** booking the same room from 100 threads gives exactly one booking.

### Frontend (React)

| Page | What you can do |
|------|-----------------|
| Login | split-screen sign-in; demo accounts fill in with one click |
| Dashboard | arrivals, guests in house and departures today; room-status donut chart; rooms waiting for cleaning |
| Room board | every room as a colour-coded tile per floor (available / occupied / dirty / cleaning / maintenance); refreshes every 10 s |
| Find a room | search free rooms by dates, guests, type and extra bed; click a room to book that type |
| New booking | form with a **live price receipt** that updates as you type; pays the deposit |
| Bookings | all bookings, filter by status |
| Booking details | stay, bill, payments and refunds; check in / check out / cancel / no-show (only the legal buttons are enabled); pay the balance; order services; final invoice |
| Guests | list, register a new guest, see a guest's bookings |
| Housekeeping | start and finish cleaning tasks |
| Reports | occupancy, revenue, ADR and RevPAR cards; revenue-by-type bar chart; nightly occupancy line chart |

- **Role-based menu:** each staff member only sees the pages their role allows.
- **Dates** are always shown as **day/month/year** (e.g. 24/12/2026), including in the date pickers
  and in messages from the backend.
- **Weekend nights** (Friday and Saturday) are marked everywhere. The booking form shows a chip per
  night, the price receipt tags them "Weekend", and the bookings list marks weekend stays.
- **Errors:** the backend's own error message is always shown, e.g. *"Check-in 01/01/2026 is in the
  past"*.
- **Design:** navy and gold "luxury hotel" theme with a serif headline font, frosted-glass cards,
  gentle animations, and a layout that works on phones.

## Requirements

| Tool  | Version | Check with      |
|-------|---------|-----------------|
| JDK   | 17+     | `java -version` |
| Maven | 3.9+    | `mvn -version`  |
| Node  | 20+     | `node -v`       |

## Build and test

```bash
mvn test                 # ~330 JUnit 5 tests (domain, JDBC/H2, concurrency, MockMvc API)
mvn test -Dtest=MoneyTest                     # one test class
mvn test -Dtest=OverbookingConcurrencyTest    # the 100-thread overbooking test
```

`SaboteurAllocatorTest` is skipped on purpose (`@Disabled`): it runs the allocator contract against a
deliberately broken allocator. Remove `@Disabled` to watch the contract tests catch the bug.

## Run

**1. The REST API** (http://localhost:8080):

```bash
mvn spring-boot:run                                              # in-memory data (lost on restart)
mvn spring-boot:run -Dspring-boot.run.arguments=--hotel.storage=jdbc   # H2 database file ./data/hotel
```

**2. The frontend** (http://localhost:5173), in a second terminal:

```bash
cd frontend
npm install
npm run dev
```

Log in with a demo account:

| Username | Password | Role         | Can do                                        |
|----------|----------|--------------|-----------------------------------------------|
| priya    | priya123 | Receptionist | search, quote, book, check in/out, pay, guests |
| meena    | meena123 | Housekeeper  | room board, cleaning tasks                    |
| arjun    | arjun123 | Manager      | everything, incl. no-show and reports         |

Seed data: 36 rooms on 5 floors (101-108 + 201-204 SINGLE, 205-208 + 301-308 + 401-406 DOUBLE,
407-408 + 501-504 SUITE),
5 guests `G-1001`…`G-1005` (G-1005 is blacklisted), coupons `WELCOME500` and `FESTIVE1000`,
peak seasons around New Year and in May, and festival dates (Christmas, New Year's Eve, ...).

**3. Plain Java, no Spring:** `mvn compile exec:java` builds the hotel with `HotelApp` (the
hand-written composition root) and prints the seeded rooms and guests. Add `-Dexec.args=--jdbc` for H2.

**Postman:** import `postman/HotelManagement.postman_collection.json`, run *Login as receptionist*
first (it stores the token), then *Create booking* (it stores the booking id).

## REST endpoints

All endpoints except login need the header `Authorization: Bearer <token>`.
Errors are always JSON `{"code": "...", "message": "..."}`:
`400` bad input · `401` not logged in · `403` role not allowed · `404` not found · `409` business rule broken.
Money is always `{"paise": 123450, "formatted": "₹1,234.50"}`.

| Method | Path | What it does | Permission |
|--------|------|--------------|------------|
| POST | `/api/auth/login` | `{username, password}` → `{token, staff}` | – |
| GET | `/api/auth/me` | who is logged in | any |
| POST | `/api/auth/logout` | forget the token | any |
| GET | `/api/rooms` | all rooms with status (room board) | any |
| GET | `/api/rooms/{number}` | one room | any |
| GET | `/api/rooms/available?checkIn&checkOut&guests&type&extraBed` | free rooms | QUOTE |
| POST | `/api/quotes` | price breakdown for a booking request | QUOTE |
| GET | `/api/bookings?status=` | list bookings | VIEW_BOOKINGS |
| GET | `/api/bookings/{id}` | one booking, incl. `allowedActions` | VIEW_BOOKINGS |
| POST | `/api/bookings` | book + pay 30% deposit. **Header `Idempotency-Key` required** | BOOK |
| PATCH | `/api/bookings/{id}/dates` | `{checkIn, checkOut}` change dates | MODIFY |
| POST | `/api/bookings/{id}/cancel` | `{reason}` cancel + refund by policy | CANCEL |
| POST | `/api/bookings/{id}/check-in` | guest arrives | CHECK_IN_OUT |
| POST | `/api/bookings/{id}/check-out` | guest leaves (balance must be 0), invoice issued | CHECK_IN_OUT |
| POST | `/api/bookings/{id}/no-show` | guest never came (after check-in day) | MARK_NO_SHOW |
| GET | `/api/bookings/{id}/folio` | running bill | VIEW_BOOKINGS |
| POST | `/api/bookings/{id}/payments` | `{parts:[{method, paise}]}` split payment, header `Idempotency-Key` | TAKE_PAYMENT |
| POST | `/api/bookings/{id}/services` | `{type, quantity}` order a service (only while checked in) | ADD_SERVICE |
| GET | `/api/bookings/{id}/services` | ordered services | VIEW_BOOKINGS |
| GET | `/api/bookings/{id}/invoice` | final invoice (after check-out) | VIEW_BOOKINGS |
| GET | `/api/service-types` | services and prices | any |
| GET | `/api/guests` | all guests | VIEW_BOOKINGS |
| GET | `/api/guests/{id}` | one guest | VIEW_BOOKINGS |
| GET | `/api/guests/{id}/bookings` | a guest's bookings | VIEW_BOOKINGS |
| POST | `/api/guests` | register `{name, email, phone, dateOfBirth, idProofType, idProofNumber}` | MANAGE_GUESTS |
| GET | `/api/housekeeping/tasks` | open cleaning tasks | any |
| POST | `/api/housekeeping/rooms/{number}/start` | start cleaning | HOUSEKEEPING |
| POST | `/api/housekeeping/rooms/{number}/complete` | finish cleaning | HOUSEKEEPING |
| GET | `/api/reports/occupancy?from&to` | occupancy % | VIEW_REPORTS |
| GET | `/api/reports/revenue?from&to` | revenue per type, ADR, RevPAR | VIEW_REPORTS |
| GET | `/api/reports/daily-occupancy?from&to` | occupancy per night | VIEW_REPORTS |

## Architecture

```
com.hotel.common          Money, Percentage, DateRange, TimeWindow, Result, DomainException
com.hotel.room / guest    value objects + entities + repository ports
com.hotel.booking         Booking (state machine), BookingService, allocation/, cancellation/, waitlist/
com.hotel.pricing         decorators, discount/, tax/
com.hotel.billing         Folio, Invoice, CreditNote, payments, retries, circuit breaker
com.hotel.notification    sealed DomainEvent, EventBus, notifiers, outbox port
com.hotel.housekeeping / services / review / staff / audit / reporting / scheduler
com.hotel.infrastructure  memory/, jdbc/ (H2), payment/, email/   <- adapters only
com.hotel.app             HotelApp + HotelConfig (composition roots), SeedData
com.hotel.api             Spring controllers, DTOs, auth, error handler
frontend/                 React + Vite + Tailwind + recharts
```

Dependency rules (checked by `DependencyRulesTest`): only `infrastructure` and `app` import
`com.hotel.infrastructure`; only `api` and `app` import Spring; nothing depends on `api` or `app`.

### Where to find each idea

| Idea | Where |
|------|-------|
| Invariants in constructors | every record (`Money`, `DateRange`, `RoomNumber`, `Email`, ...), `Booking`, `Guest` |
| State machines | `BookingStatus`, `RoomStatus`, `HousekeepingTask` |
| Design by contract + LSP | `RoomAllocator` Javadoc, `RoomAllocatorContractTest`, `SaboteurAllocator` |
| Strategy | `RoomAllocator`s, `Discount`s, `CancellationPolicy`, `TaxPolicy` |
| Decorator | `WeekendSurcharge`, `SeasonalPricing`, `FestivalPricing`, `OccupancyPricing`, `UpgradeAllocator`, `RetryingPaymentGateway` (`DecoratorOrderTest`) |
| Proxy | `SecuredBookingService` (permissions + audit) |
| Observer | `EventBus` + `EmailNotifier`, `SmsNotifier`, `HousekeepingService`, `Waitlist`, `AuditLog` |
| Builder | `BookingRequest.Builder` |
| Template method | `ScheduledJob` |
| Adapter / ports & adapters | repositories, `PaymentGateway` → `FakePaymentGateway`, `RazorpayAdapter` |
| Idempotency | `IdempotencyKey`, `FakePaymentGateway`, `BookingService.book`, `PaymentChaosTest` |
| Retries, backoff, circuit breaker | `RetryingPaymentGateway`, `CircuitBreaker`, `CircuitBreakerTest` |
| Compensation | failed deposit releases the hold; failed split payment refunds earlier parts |
| Concurrency | per-room `ReentrantLock` in `BookingService`, `OverbookingConcurrencyTest` |
| Optimistic locking | `JdbcBookingRepository` (`UPDATE ... WHERE version = ?`) |
| Transactional outbox | `JdbcBookingRepository` + `OutboxRepository` + `OutboxPublisherJob`, `OutboxTransactionTest` |
| Money without floating point | `Money` (long paise, round half up), `TaxPolicy.discountedNights` |

### Assumptions (business rules the brief left open)

- The 50% price floor is measured against the sum of plain base rates (before surcharges).
- GST slab is chosen per night on that night's price **after** discount (the discount is shared
  between nights in proportion to their price).
- "Hours before check-in" means hours before 14:00 on the check-in date.
- An extra bed raises a room's capacity by one; the extra person pays the ₹800 extra-guest fee.
- A free upgrade (`UpgradeAllocator`) is charged at the price of the type the guest asked for.
- Coupons are flat rupee amounts; they are not re-applied when a booking's dates change.
- A booking can be marked no-show from the day after its check-in date; the deposit is kept.
