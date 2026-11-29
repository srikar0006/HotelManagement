package com.hotel.booking;

import com.hotel.billing.BillingService;
import com.hotel.billing.Deposit;
import com.hotel.billing.IdempotencyKey;
import com.hotel.billing.PaymentFailedException;
import com.hotel.billing.PaymentMethod;
import com.hotel.billing.PaymentResult;
import com.hotel.billing.PaymentSplit;
import com.hotel.billing.RefundService;
import com.hotel.booking.allocation.RoomAllocator;
import com.hotel.booking.cancellation.CancellationPolicy;
import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.common.NotFoundException;
import com.hotel.guest.Guest;
import com.hotel.guest.GuestId;
import com.hotel.guest.GuestRepository;
import com.hotel.notification.BookingCancelled;
import com.hotel.notification.BookingConfirmed;
import com.hotel.notification.CheckedOut;
import com.hotel.notification.NoShowMarked;
import com.hotel.notification.RoomReleased;
import com.hotel.pricing.PriceQuote;
import com.hotel.pricing.PriceQuoter;
import com.hotel.pricing.discount.Coupon;
import com.hotel.pricing.discount.CouponRepository;
import com.hotel.room.Room;
import com.hotel.room.RoomId;
import com.hotel.room.RoomRepository;
import com.hotel.room.RoomSearchCriteria;
import com.hotel.room.RoomType;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * Application service for the booking life cycle. It loads objects, asks them to do the work,
 * raises domain events on the booking, and saves. Business rules live in the domain objects.
 */
public class BookingService implements BookingOperations {

    private final RoomRepository rooms;
    private final GuestRepository guests;
    private final BookingRepository bookings;
    private final CouponRepository coupons;
    private final RoomAllocator allocator;
    private final StayRules stayRules;
    private final PriceQuoter quoter;
    private final BillingService billing;
    private final RefundService refunds;
    private final Clock clock;
    /** Which booking each idempotency key created, so repeating a request returns the same booking. */
    private final Map<IdempotencyKey, BookingId> bookingsByKey = new ConcurrentHashMap<>();
    /** One lock per idempotency key, so two identical requests arriving together do not both book. */
    private final Map<IdempotencyKey, Object> keyLocks = new ConcurrentHashMap<>();
    /**
     * One lock per room. Why: "is the room free?" followed by "save my booking" is a check-then-act.
     * Without a lock, 100 threads can all see the room as free before any of them saves (the
     * OverbookingConcurrencyTest proves this). Holding the room's lock from the check to the save
     * makes the two steps one atomic step for that room, while bookings of OTHER rooms still run in
     * parallel. ReentrantLock (not synchronized) because we lock a different object per room.
     * This protects one running program; the database's optimistic locking protects across programs.
     */
    private final Map<RoomId, ReentrantLock> roomLocks = new ConcurrentHashMap<>();

    /** How many times to pick another room if someone else took ours while we were deciding. */
    private static final int MAX_ALLOCATION_ATTEMPTS = 10;

    public BookingService(RoomRepository rooms, GuestRepository guests, BookingRepository bookings,
                          CouponRepository coupons, RoomAllocator allocator, StayRules stayRules,
                          PriceQuoter quoter, BillingService billing, RefundService refunds, Clock clock) {
        this.rooms = Objects.requireNonNull(rooms);
        this.guests = Objects.requireNonNull(guests);
        this.bookings = Objects.requireNonNull(bookings);
        this.coupons = Objects.requireNonNull(coupons);
        this.allocator = Objects.requireNonNull(allocator);
        this.stayRules = Objects.requireNonNull(stayRules);
        this.quoter = Objects.requireNonNull(quoter);
        this.billing = Objects.requireNonNull(billing);
        this.refunds = Objects.requireNonNull(refunds);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public List<Room> searchAvailable(RoomSearchCriteria criteria) {
        List<Booking> activeBookings = bookings.findActiveOverlapping(criteria.stay());
        return rooms.findAll().stream()
                .filter(room -> RoomAllocator.isSuitableAndFree(room, criteria, activeBookings))
                .toList();
    }

    /** Prices a request without booking anything. */
    @Override
    public PriceQuote quote(BookingRequest request) {
        Guest guest = findGuest(request.guestId());
        stayRules.check(request.stay());
        RoomType type = request.roomType();
        if (type == null) {
            type = allocateRoom(request, null).type();
        }
        return priceFor(request, guest, type);
    }

    /**
     * Books a room and takes the 30% deposit. On success the booking is CONFIRMED.
     * If the deposit fails, the booking is cancelled so its room hold is released (compensation)
     * and PaymentFailedException is thrown. Repeating a call with the same key returns the same
     * booking and never charges twice.
     */
    @Override
    public Booking book(BookingRequest request, PaymentMethod depositMethod, IdempotencyKey key) {
        synchronized (keyLocks.computeIfAbsent(key, k -> new Object())) {
            BookingId earlier = bookingsByKey.get(key);
            if (earlier != null) {
                return find(earlier);
            }
            Booking booking = createPendingBooking(request);
            bookingsByKey.put(key, booking.id());
            return payDepositAndConfirm(booking, request, depositMethod, key);
        }
    }

    /** Step 1 of booking: check the rules, pick a room, price it, and hold it for 10 minutes. */
    private Booking createPendingBooking(BookingRequest request) {
        Guest guest = findGuest(request.guestId());
        // Invariant: blacklisted guests cannot book
        if (!guest.canBook()) {
            throw new DomainException("Guest " + guest.name() + " is blacklisted and cannot book");
        }
        stayRules.check(request.stay());

        for (int attempt = 0; attempt < MAX_ALLOCATION_ATTEMPTS; attempt++) {
            // Choose a room without a lock (fast), then lock just that room and check again.
            Room room = allocateRoom(request, null);
            Booking booking = withRoomLock(room.id(), () -> holdIfStillFree(room, request, guest));
            if (booking != null) {
                return booking;
            }
            // Someone else took this room between our choice and our lock: choose again.
        }
        throw new DomainException("The hotel is very busy right now; please try again");
    }

    /** Runs under the room's lock: re-checks the room is free, then saves a PENDING booking. */
    private Booking holdIfStillFree(Room room, BookingRequest request, Guest guest) {
        List<Booking> activeNow = bookings.findActiveOverlapping(request.stay());
        if (!RoomAllocator.isFree(room, request.stay(), activeNow)) {
            return null;
        }
        // A free upgrade is charged at the type the guest asked for.
        RoomType pricedType = request.roomType() != null ? request.roomType() : room.type();
        PriceQuote quote = priceFor(request, guest, pricedType);
        Booking booking = Booking.create(BookingId.newId(), guest.id(), BookedRoom.of(room, request.occupancy()),
                request.stay(), request.ratePlan(), quote.preTaxTotal(), quote.tax(), clock.instant());
        bookings.save(booking);
        return booking;
    }

    /** Runs the action while holding the lock of one room; always unlocks, even on an exception. */
    private <T> T withRoomLock(RoomId roomId, Supplier<T> action) {
        ReentrantLock lock = roomLocks.computeIfAbsent(roomId, id -> new ReentrantLock());
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    /** Step 2 of booking: take the deposit, then confirm - or undo the hold if payment fails. */
    private Booking payDepositAndConfirm(Booking booking, BookingRequest request, PaymentMethod method,
                                         IdempotencyKey key) {
        billing.openFolio(booking);
        Deposit deposit = Deposit.requiredFor(booking.total());
        PaymentResult result = billing.pay(booking.id(), PaymentSplit.single(method, deposit.amount()),
                key.derive("deposit"));
        if (!result.isSuccess()) {
            cancelAndRelease(booking, "Deposit payment failed: " + result.describe(), Money.ZERO);
            bookings.save(booking);
            throw new PaymentFailedException("Deposit of " + deposit.amount() + " failed (" + result.describe()
                    + "). The room hold was released; please try again.");
        }
        booking.confirm();
        booking.record(new BookingConfirmed(booking.id(), booking.guestId(), booking.room().roomNumber(),
                booking.stay(), booking.total(), clock.instant()));
        redeemCoupon(request, booking.guestId());
        bookings.save(booking);
        return booking;
    }

    /** Changes the dates of a booking that has not started. Coupons are not re-applied. */
    @Override
    public Booking modify(BookingId id, DateRange newStay) {
        Booking booking = find(id);
        if (booking.status() != BookingStatus.PENDING && booking.status() != BookingStatus.CONFIRMED) {
            throw new DomainException("Booking " + id + " is " + booking.status() + " and can no longer be changed");
        }
        stayRules.check(newStay);
        BookingRequest request = BookingRequest.builder().guest(booking.guestId()).stay(newStay)
                .roomType(booking.room().roomType()).adults(booking.room().occupancy().adults())
                .children(booking.room().occupancy().childAges()).extraBed(booking.room().occupancy().extraBed())
                .ratePlan(booking.ratePlan()).build();
        Room room = allocateRoom(request, booking);
        return withRoomLock(room.id(), () -> moveBooking(booking, room, request));
    }

    /** Runs under the room's lock: re-checks the room, then moves the booking and its bill. */
    private Booking moveBooking(Booking booking, Room room, BookingRequest request) {
        DateRange newStay = request.stay();
        List<Booking> activeNow = bookings.findActiveOverlapping(newStay).stream()
                .filter(other -> !other.equals(booking)).toList();
        if (!RoomAllocator.isFree(room, newStay, activeNow)) {
            throw new DomainException("Room " + room.number() + " was just taken for " + newStay + "; please retry");
        }
        PriceQuote quote = priceFor(request, findGuest(booking.guestId()), booking.room().roomType());

        // Check money first, so a failure leaves the booking unchanged.
        Money paid = billing.amountPaid(booking.id());
        if (paid.isGreaterThan(quote.total())) {
            throw new DomainException("New total " + quote.total() + " is below the " + paid
                    + " already paid; cancel and rebook instead");
        }
        booking.modify(BookedRoom.of(room, booking.room().occupancy()), newStay, quote.preTaxTotal(), quote.tax());
        billing.repriceRoom(booking);
        bookings.save(booking);
        return booking;
    }

    /** Cancels and refunds according to the booking's cancellation policy. */
    @Override
    public Booking cancel(BookingId id, String reason) {
        Booking booking = find(id);
        CancellationPolicy policy = CancellationPolicy.forPlan(booking.ratePlan());
        Duration beforeCheckIn = Duration.between(clock.instant(), booking.stay().checkInMoment(clock.getZone()));
        Money paid = billing.hasFolio(id) ? billing.amountPaid(id) : Money.ZERO;
        Money refund = policy.refundFor(paid, beforeCheckIn);

        cancelAndRelease(booking, reason, refund);
        bookings.save(booking);
        if (!refund.isZero()) {
            refunds.refund(id, refund, IdempotencyKey.of("cancel-" + id));
        }
        return booking;
    }

    /** The guest arrives: booking becomes CHECKED_IN and the room OCCUPIED. */
    @Override
    public Booking checkIn(BookingId id) {
        Booking booking = find(id);
        Room room = findRoom(booking);
        // Check both objects first, so a failure leaves neither of them half-changed.
        if (!room.isAssignable()) {
            throw new DomainException("Room " + room.number() + " is " + room.status() + " and cannot be assigned");
        }
        booking.checkIn(LocalDate.now(clock));
        room.occupy();
        rooms.save(room);
        bookings.save(booking);
        return booking;
    }

    /** The guest leaves: booking becomes CHECKED_OUT, the room DIRTY, and the invoice final. */
    @Override
    public Booking checkOut(BookingId id) {
        Booking booking = find(id);
        Room room = findRoom(booking);
        // Invariant: a guest cannot check out while money is still owed
        Money due = billing.balanceDue(id);
        if (!due.isZero()) {
            throw new DomainException("Booking " + id + " still owes " + due + "; please pay before check-out");
        }
        booking.checkOut();
        billing.finaliseInvoice(id);
        room.markDirty();
        rooms.save(room);
        booking.record(new CheckedOut(booking.id(), booking.guestId(), booking.roomId(), clock.instant()));
        bookings.save(booking);
        return booking;
    }

    /** The guest never came. The deposit is kept. */
    @Override
    public Booking markNoShow(BookingId id) {
        Booking booking = find(id);
        booking.markNoShow(LocalDate.now(clock));
        booking.record(new NoShowMarked(booking.id(), booking.guestId(), clock.instant()));
        booking.record(roomReleased(booking));
        bookings.save(booking);
        return booking;
    }

    /** For HoldExpiryJob: cancels PENDING bookings whose 10-minute hold ran out. Returns how many. */
    public int expireHolds() {
        int expired = 0;
        for (Booking booking : bookings.findByStatus(BookingStatus.PENDING)) {
            if (booking.expireHoldIfDue(clock.instant())) {
                booking.record(new BookingCancelled(booking.id(), booking.guestId(), booking.cancellationReason(),
                        Money.ZERO, clock.instant()));
                booking.record(roomReleased(booking));
                bookings.save(booking);
                expired++;
            }
        }
        return expired;
    }

    /** For NoShowJob: marks every CONFIRMED booking whose check-in day is over. Returns how many. */
    public int markAllNoShows() {
        LocalDate today = LocalDate.now(clock);
        int marked = 0;
        for (Booking booking : bookings.findByStatus(BookingStatus.CONFIRMED)) {
            if (today.isAfter(booking.stay().checkIn())) {
                markNoShow(booking.id());
                marked++;
            }
        }
        return marked;
    }

    @Override
    public Booking find(BookingId id) {
        return bookings.findById(id).orElseThrow(() -> new NotFoundException("No booking with id " + id));
    }

    @Override
    public List<Booking> findAll() {
        return bookings.findAll();
    }

    // ---- helpers --------------------------------------------------------------------

    private void cancelAndRelease(Booking booking, String reason, Money refund) {
        booking.cancel(reason);
        booking.record(new BookingCancelled(booking.id(), booking.guestId(), reason, refund, clock.instant()));
        booking.record(roomReleased(booking));
    }

    private RoomReleased roomReleased(Booking booking) {
        return new RoomReleased(booking.roomId(), booking.room().roomType(), booking.stay(), clock.instant());
    }

    private PriceQuote priceFor(BookingRequest request, Guest guest, RoomType type) {
        int extraGuests = request.occupancy().extraGuestsFor(type);
        return quoter.quote(guest.id(), guest.tier(), type, extraGuests, request.stay(), request.couponCode());
    }

    /**
     * Picks a room via the allocator. "ignore" is a booking being modified: its own nights do not
     * count as taken (null when booking something new).
     */
    private Room allocateRoom(BookingRequest request, Booking ignore) {
        List<Booking> activeBookings = bookings.findActiveOverlapping(request.stay()).stream()
                .filter(booking -> !booking.equals(ignore))
                .toList();
        Room room = preferCurrentRoom(request, ignore, activeBookings);
        if (room == null) {
            room = allocator.allocate(request.toSearchCriteria(), rooms.findAll(), activeBookings)
                    .orElseThrow(() -> new DomainException("No room available for " + request.stay()));
        }
        // Defensive check: never trust the allocator blindly with the most important invariant.
        // Invariant: no two active bookings for the same room overlap
        if (!RoomAllocator.isFree(room, request.stay(), activeBookings)) {
            throw new DomainException("Room " + room.number() + " is already booked for " + request.stay());
        }
        return room;
    }

    /** When modifying, keep the guest in the same room if it is still free for the new dates. */
    private Room preferCurrentRoom(BookingRequest request, Booking modifying, List<Booking> activeBookings) {
        if (modifying == null) {
            return null;
        }
        Room current = findRoom(modifying);
        boolean stillFits = RoomAllocator.isSuitableAndFree(current, request.toSearchCriteria(), activeBookings);
        return stillFits ? current : null;
    }

    private void redeemCoupon(BookingRequest request, GuestId guestId) {
        if (request.hasCoupon()) {
            Coupon coupon = coupons.findByCode(request.couponCode())
                    .orElseThrow(() -> new NotFoundException("Unknown coupon code " + request.couponCode()));
            coupon.redeem(guestId);
            coupons.save(coupon);
        }
    }

    private Guest findGuest(GuestId id) {
        return guests.findById(id).orElseThrow(() -> new NotFoundException("No guest with id " + id));
    }

    private Room findRoom(Booking booking) {
        return rooms.findById(booking.roomId())
                .orElseThrow(() -> new NotFoundException("No room with id " + booking.roomId()));
    }
}
