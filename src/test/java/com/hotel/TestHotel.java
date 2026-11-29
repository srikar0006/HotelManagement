package com.hotel;

import com.hotel.audit.AuditLog;
import com.hotel.billing.BillingService;
import com.hotel.billing.IdempotencyKey;
import com.hotel.billing.PaymentGateway;
import com.hotel.billing.PaymentMethod;
import com.hotel.billing.RefundService;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingRepository;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.BookingService;
import com.hotel.booking.HotelOccupancy;
import com.hotel.booking.StayRules;
import com.hotel.booking.TestData;
import com.hotel.booking.allocation.FirstAvailableAllocator;
import com.hotel.booking.waitlist.Waitlist;
import com.hotel.guest.Guest;
import com.hotel.guest.GuestRepository;
import com.hotel.housekeeping.HousekeepingService;
import com.hotel.infrastructure.memory.InMemoryBookingRepository;
import com.hotel.infrastructure.memory.InMemoryCouponRepository;
import com.hotel.infrastructure.memory.InMemoryGuestRepository;
import com.hotel.infrastructure.memory.InMemoryRoomRepository;
import com.hotel.infrastructure.jdbc.JdbcBookingRepository;
import com.hotel.infrastructure.jdbc.JdbcDatabase;
import com.hotel.infrastructure.jdbc.JdbcGuestRepository;
import com.hotel.infrastructure.jdbc.JdbcRoomRepository;
import com.hotel.infrastructure.jdbc.OutboxRepository;
import com.hotel.infrastructure.payment.FakePaymentGateway;
import com.hotel.notification.DomainEvent;
import com.hotel.notification.EventBus;
import com.hotel.pricing.BaseRatePricing;
import com.hotel.pricing.PriceQuoter;
import com.hotel.pricing.StayPriceCalculator;
import com.hotel.pricing.WeekendSurcharge;
import com.hotel.pricing.discount.DiscountStackingRule;
import com.hotel.pricing.tax.GstSlabPolicy;
import com.hotel.review.ReviewService;
import com.hotel.room.Room;
import com.hotel.room.RoomRepository;
import com.hotel.room.RoomType;
import com.hotel.scheduler.OutboxPublisherJob;
import com.hotel.services.ServiceOrderService;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A small, fully wired hotel for tests (a mini composition root). Fields are public on purpose
 * so a test can reach any part it needs. Uses the fixed TestData clock unless given another.
 */
public class TestHotel {

    public final Clock clock;
    public final EventBus events;
    /** Every event published, in order, so tests can check what happened. */
    public final List<DomainEvent> publishedEvents = new CopyOnWriteArrayList<>();
    public final RoomRepository rooms;
    public final GuestRepository guests;
    public final BookingRepository bookings;
    public final InMemoryCouponRepository coupons = new InMemoryCouponRepository();
    /** Only set in JDBC mode: delivers outbox events to the bus when a test calls publishOutbox(). */
    public final OutboxPublisherJob outboxPublisher;
    public final PaymentGateway gateway;
    public final BillingService billing;
    public final RefundService refunds;
    public final BookingService bookingService;
    public final AuditLog audit;
    public final HousekeepingService housekeeping;
    public final ServiceOrderService serviceOrders;
    public final ReviewService reviews;
    public final Waitlist waitlist;

    public TestHotel() {
        this(TestData.CLOCK, FakePaymentGateway.reliable());
    }

    public TestHotel(Clock clock, PaymentGateway gateway) {
        this(clock, gateway, new EventBus(), null);
    }

    /** A hotel whose rooms, guests and bookings live in an H2 database (the outbox is used for events). */
    public static TestHotel jdbc(JdbcDatabase db) {
        return new TestHotel(TestData.CLOCK, FakePaymentGateway.reliable(), new EventBus(), db);
    }

    private TestHotel(Clock clock, PaymentGateway gateway, EventBus events, JdbcDatabase db) {
        this.clock = clock;
        this.gateway = gateway;
        this.events = events;
        if (db == null) {
            rooms = new InMemoryRoomRepository();
            guests = new InMemoryGuestRepository();
            bookings = new InMemoryBookingRepository(events);
            outboxPublisher = null;
        } else {
            db.createSchema();
            OutboxRepository outbox = new OutboxRepository(db, clock);
            rooms = new JdbcRoomRepository(db);
            guests = new JdbcGuestRepository(db);
            bookings = new JdbcBookingRepository(db, outbox);
            outboxPublisher = new OutboxPublisherJob(outbox, events);
        }
        BaseRatePricing base = BaseRatePricing.standard();
        StayPriceCalculator calculator = new StayPriceCalculator(base, new WeekendSurcharge(base));
        PriceQuoter quoter = new PriceQuoter(calculator, DiscountStackingRule.standard(), new GstSlabPolicy(),
                coupons, new HotelOccupancy(rooms, bookings), clock);
        billing = new BillingService(gateway, clock);
        refunds = new RefundService(billing, gateway, clock);
        bookingService = new BookingService(rooms, guests, bookings, coupons, new FirstAvailableAllocator(),
                new StayRules(clock), quoter, billing, refunds, clock);
        audit = new AuditLog(clock);
        housekeeping = new HousekeepingService(rooms, clock);
        serviceOrders = new ServiceOrderService(bookings, billing, clock);
        reviews = new ReviewService(bookings, clock);
        waitlist = new Waitlist(events, clock);

        events.subscribe(publishedEvents::add);
        events.subscribe(housekeeping);
        events.subscribe(waitlist);
        events.subscribe(audit);
    }

    public Room addRoom(int number, RoomType type) {
        Room room = TestData.room(number, type);
        rooms.save(room);
        return room;
    }

    public Guest addGuest(String id) {
        Guest guest = TestData.guest(id);
        guests.save(guest);
        return guest;
    }

    /** Books and pays the deposit by card with a fresh key. */
    public Booking book(BookingRequest request) {
        return bookingService.book(request, PaymentMethod.CARD, IdempotencyKey.random());
    }

    /** Pays whatever is still owed in cash. */
    public void payBalance(Booking booking) {
        var due = billing.balanceDue(booking.id());
        if (!due.isZero()) {
            billing.pay(booking.id(), com.hotel.billing.PaymentSplit.single(PaymentMethod.CASH, due),
                    IdempotencyKey.random());
        }
    }

    /** JDBC mode only: moves waiting outbox events onto the bus, like the scheduled job would. */
    public int publishOutbox() {
        return outboxPublisher.runOnce();
    }

    /** Events of one kind, e.g. eventsOf(BookingConfirmed.class). */
    public <E extends DomainEvent> List<E> eventsOf(Class<E> type) {
        return publishedEvents.stream().filter(type::isInstance).map(type::cast).toList();
    }
}
