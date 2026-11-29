package com.hotel.app;

import com.hotel.api.auth.StaffAccounts;
import com.hotel.audit.AuditLog;
import com.hotel.billing.BillingService;
import com.hotel.billing.CircuitBreaker;
import com.hotel.billing.PaymentGateway;
import com.hotel.billing.RefundService;
import com.hotel.billing.RetryingPaymentGateway;
import com.hotel.booking.BookingRepository;
import com.hotel.booking.BookingService;
import com.hotel.booking.HotelOccupancy;
import com.hotel.booking.StayRules;
import com.hotel.booking.allocation.CheapestRoomAllocator;
import com.hotel.booking.allocation.UpgradeAllocator;
import com.hotel.booking.waitlist.Waitlist;
import com.hotel.guest.GuestRepository;
import com.hotel.housekeeping.HousekeepingService;
import com.hotel.infrastructure.email.ConsoleEmailSender;
import com.hotel.infrastructure.jdbc.JdbcBookingRepository;
import com.hotel.infrastructure.jdbc.JdbcDatabase;
import com.hotel.infrastructure.jdbc.JdbcGuestRepository;
import com.hotel.infrastructure.jdbc.JdbcRoomRepository;
import com.hotel.infrastructure.jdbc.OutboxRepository;
import com.hotel.infrastructure.memory.InMemoryBookingRepository;
import com.hotel.infrastructure.memory.InMemoryCouponRepository;
import com.hotel.infrastructure.memory.InMemoryGuestRepository;
import com.hotel.infrastructure.memory.InMemoryRoomRepository;
import com.hotel.infrastructure.payment.FakePaymentGateway;
import com.hotel.notification.EmailNotifier;
import com.hotel.notification.EventBus;
import com.hotel.notification.SmsNotifier;
import com.hotel.pricing.BaseRatePricing;
import com.hotel.pricing.OccupancyRateProvider;
import com.hotel.pricing.PriceQuoter;
import com.hotel.pricing.StayPriceCalculator;
import com.hotel.pricing.discount.CouponRepository;
import com.hotel.pricing.discount.DiscountStackingRule;
import com.hotel.pricing.tax.GstSlabPolicy;
import com.hotel.reporting.ReportService;
import com.hotel.review.ReviewService;
import com.hotel.room.RoomRepository;
import com.hotel.scheduler.HoldExpiryJob;
import com.hotel.scheduler.NoShowJob;
import com.hotel.scheduler.OutboxPublisherJob;
import com.hotel.services.ServiceOrderService;
import com.hotel.staff.Staff;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

/**
 * Spring version of the composition root: the same wiring as HotelApp, written as @Bean methods.
 * Settings (application.properties):
 *   hotel.storage=memory|jdbc     which repositories to use
 *   hotel.fixed-time=...          optional ISO instant to freeze "now" (used by tests)
 */
@Configuration
public class HotelConfig {

    private final boolean useJdbc;

    public HotelConfig(@Value("${hotel.storage:memory}") String storage) {
        this.useJdbc = storage.equalsIgnoreCase("jdbc");
    }

    // ---- time and events ------------------------------------------------------------------

    @Bean
    public Clock clock(@Value("${hotel.fixed-time:}") String fixedTime) {
        if (fixedTime.isBlank()) {
            return Clock.system(HotelApp.HOTEL_ZONE);
        }
        return Clock.fixed(Instant.parse(fixedTime), HotelApp.HOTEL_ZONE);
    }

    @Bean
    public EventBus eventBus() {
        return new EventBus();
    }

    // ---- storage: the one switch between memory and H2 ---------------------------------------

    @Bean
    public JdbcDatabase jdbcDatabase(@Value("${hotel.db-path:./data/hotel}") String path) {
        JdbcDatabase db = JdbcDatabase.file(path);
        if (useJdbc) {
            db.createSchema();
        }
        return db;
    }

    @Bean
    public OutboxRepository outboxRepository(JdbcDatabase db, Clock clock) {
        return new OutboxRepository(db, clock);
    }

    @Bean
    public RoomRepository roomRepository(JdbcDatabase db) {
        return useJdbc ? new JdbcRoomRepository(db) : new InMemoryRoomRepository();
    }

    @Bean
    public GuestRepository guestRepository(JdbcDatabase db) {
        return useJdbc ? new JdbcGuestRepository(db) : new InMemoryGuestRepository();
    }

    @Bean
    public BookingRepository bookingRepository(JdbcDatabase db, OutboxRepository outbox, EventBus events) {
        return useJdbc ? new JdbcBookingRepository(db, outbox) : new InMemoryBookingRepository(events);
    }

    @Bean
    public CouponRepository couponRepository() {
        return new InMemoryCouponRepository();
    }

    // ---- pricing --------------------------------------------------------------------------

    @Bean
    public BaseRatePricing baseRatePricing() {
        return BaseRatePricing.standard();
    }

    @Bean
    public OccupancyRateProvider occupancyRateProvider(RoomRepository rooms, BookingRepository bookings) {
        return new HotelOccupancy(rooms, bookings);
    }

    @Bean
    public PriceQuoter priceQuoter(BaseRatePricing base, OccupancyRateProvider occupancy, CouponRepository coupons,
                                   Clock clock) {
        StayPriceCalculator calculator = new StayPriceCalculator(base,
                HotelApp.pricingChain(base, HotelApp.defaultCalendar(), occupancy));
        return new PriceQuoter(calculator, DiscountStackingRule.standard(), new GstSlabPolicy(), coupons, occupancy, clock);
    }

    // ---- payments -------------------------------------------------------------------------

    @Bean
    public PaymentGateway paymentGateway(Clock clock) {
        return new RetryingPaymentGateway(FakePaymentGateway.reliable(),
                new CircuitBreaker(5, Duration.ofSeconds(30), clock), RetryingPaymentGateway.Sleeper.real(), new Random());
    }

    @Bean
    public BillingService billingService(PaymentGateway gateway, Clock clock) {
        return new BillingService(gateway, clock);
    }

    @Bean
    public RefundService refundService(BillingService billing, PaymentGateway gateway, Clock clock) {
        return new RefundService(billing, gateway, clock);
    }

    // ---- services -------------------------------------------------------------------------

    @Bean
    public BookingService bookingService(RoomRepository rooms, GuestRepository guests, BookingRepository bookings,
                                         CouponRepository coupons, BaseRatePricing base, PriceQuoter quoter,
                                         BillingService billing, RefundService refunds, Clock clock) {
        return new BookingService(rooms, guests, bookings, coupons,
                new UpgradeAllocator(new CheapestRoomAllocator(base.rates())), new StayRules(clock),
                quoter, billing, refunds, clock);
    }

    @Bean
    public HousekeepingService housekeepingService(RoomRepository rooms, Clock clock) {
        return new HousekeepingService(rooms, clock);
    }

    @Bean
    public ServiceOrderService serviceOrderService(BookingRepository bookings, BillingService billing, Clock clock) {
        return new ServiceOrderService(bookings, billing, clock);
    }

    @Bean
    public ReviewService reviewService(BookingRepository bookings, Clock clock) {
        return new ReviewService(bookings, clock);
    }

    @Bean
    public Waitlist waitlist(EventBus events, Clock clock) {
        return new Waitlist(events, clock);
    }

    @Bean
    public AuditLog auditLog(Clock clock) {
        return new AuditLog(clock);
    }

    @Bean
    public ReportService reportService(RoomRepository rooms, BookingRepository bookings) {
        return new ReportService(rooms, bookings);
    }

    // ---- staff logins (demo passwords; see README) ----------------------------------------

    @Bean
    public StaffAccounts staffAccounts() {
        List<Staff> staff = HotelApp.defaultStaff();
        return new StaffAccounts(Map.of(
                "priya", new StaffAccounts.Account("priya123", staff.get(0)),
                "meena", new StaffAccounts.Account("meena123", staff.get(1)),
                "arjun", new StaffAccounts.Account("arjun123", staff.get(2))));
    }

    // ---- start-up work: listeners, seed data, background jobs ------------------------------

    @Bean
    public ApplicationRunner subscribeListeners(EventBus events, GuestRepository guests, HousekeepingService housekeeping,
                                                Waitlist waitlist, AuditLog audit) {
        return args -> {
            events.subscribe(new EmailNotifier(new ConsoleEmailSender(System.out), guests));
            events.subscribe(new SmsNotifier((phone, text) -> System.out.println("[SMS to " + phone + "] " + text), guests));
            events.subscribe(housekeeping);
            events.subscribe(waitlist);
            events.subscribe(audit);
        };
    }

    @Bean
    public ApplicationRunner seedData(@Value("${hotel.seed:true}") boolean seed, RoomRepository rooms,
                                      GuestRepository guests, CouponRepository coupons, Clock clock) {
        return args -> {
            if (seed) {
                SeedData.seedIfEmpty(rooms, guests, coupons, clock);
            }
        };
    }

    @Bean(destroyMethod = "shutdownNow")
    public ScheduledExecutorService scheduler(BookingService bookings, OutboxRepository outbox, EventBus events) {
        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
        new HoldExpiryJob(bookings).scheduleOn(scheduler, Duration.ofSeconds(30));
        new NoShowJob(bookings).scheduleOn(scheduler, Duration.ofHours(1));
        if (useJdbc) {
            new OutboxPublisherJob(outbox, events).scheduleOn(scheduler, Duration.ofSeconds(2));
        }
        return scheduler;
    }
}
