package com.hotel.app;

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
import com.hotel.common.DateRange;
import com.hotel.common.Money;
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
import com.hotel.pricing.FestivalPricing;
import com.hotel.pricing.OccupancyPricing;
import com.hotel.pricing.OccupancyRateProvider;
import com.hotel.pricing.PriceQuoter;
import com.hotel.pricing.PricingPolicy;
import com.hotel.pricing.SeasonCalendar;
import com.hotel.pricing.SeasonalPricing;
import com.hotel.pricing.StayPriceCalculator;
import com.hotel.pricing.WeekendSurcharge;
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
import com.hotel.staff.Role;
import com.hotel.staff.Staff;
import com.hotel.staff.StaffId;

import java.io.PrintStream;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

/**
 * Composition root: the ONLY place that knows every concrete class and connects them.
 * Everything else depends on interfaces. Switch storage with one flag: --jdbc (H2 file) or in-memory.
 */
public final class HotelApp {

    public static final ZoneId HOTEL_ZONE = ZoneId.of("Asia/Kolkata");

    public final Clock clock;
    public final EventBus events = new EventBus();
    public final RoomRepository rooms;
    public final GuestRepository guests;
    public final BookingRepository bookings;
    public final CouponRepository coupons = new InMemoryCouponRepository();
    public final SeasonCalendar calendar = defaultCalendar();
    public final BaseRatePricing baseRates = BaseRatePricing.standard();
    public final BillingService billing;
    public final RefundService refunds;
    public final BookingService bookingService;
    public final HousekeepingService housekeeping;
    public final ServiceOrderService serviceOrders;
    public final ReviewService reviews;
    public final Waitlist waitlist;
    public final AuditLog audit;
    public final ReportService reports;
    public final List<Staff> staff = defaultStaff();

    private final OutboxPublisherJob outboxJob;
    private ScheduledExecutorService scheduler;

    /** Builds and seeds the hotel and prints a summary. Use HotelApiApplication for the REST API. */
    public static void main(String[] args) {
        boolean useJdbc = Arrays.asList(args).contains("--jdbc");
        HotelApp app = new HotelApp(useJdbc, Clock.system(HOTEL_ZONE), System.out);
        app.seedIfEmpty();
        System.out.println("Hotel ready (" + (useJdbc ? "H2 database ./data/hotel" : "in-memory") + "):");
        app.rooms.findAll().forEach(room -> System.out.println("  " + room));
        app.guests.findAll().forEach(guest -> System.out.println("  " + guest));
        System.out.println("Start the REST API with: mvn spring-boot:run");
    }

    public HotelApp(boolean useJdbc, Clock clock, PrintStream out) {
        this.clock = clock;

        // 1. Storage: the one switch between in-memory and database.
        if (useJdbc) {
            JdbcDatabase db = JdbcDatabase.file("./data/hotel");
            db.createSchema();
            OutboxRepository outbox = new OutboxRepository(db, clock);
            rooms = new JdbcRoomRepository(db);
            guests = new JdbcGuestRepository(db);
            bookings = new JdbcBookingRepository(db, outbox);
            outboxJob = new OutboxPublisherJob(outbox, events);
        } else {
            rooms = new InMemoryRoomRepository();
            guests = new InMemoryGuestRepository();
            bookings = new InMemoryBookingRepository(events);
            outboxJob = null;
        }

        // 2. Pricing: decorators wrapped in a fixed, documented order.
        OccupancyRateProvider occupancy = new HotelOccupancy(rooms, bookings);
        PricingPolicy fullPricing = pricingChain(baseRates, calendar, occupancy);
        PriceQuoter quoter = new PriceQuoter(new StayPriceCalculator(baseRates, fullPricing),
                DiscountStackingRule.standard(), new GstSlabPolicy(), coupons, occupancy, clock);

        // 3. Payments: fake provider, wrapped in retries + circuit breaker.
        PaymentGateway gateway = new RetryingPaymentGateway(FakePaymentGateway.reliable(),
                new CircuitBreaker(5, Duration.ofSeconds(30), clock), RetryingPaymentGateway.Sleeper.real(), new Random());
        billing = new BillingService(gateway, clock);
        refunds = new RefundService(billing, gateway, clock);

        // 4. Booking and supporting services.
        bookingService = new BookingService(rooms, guests, bookings, coupons,
                new UpgradeAllocator(new CheapestRoomAllocator(baseRates.rates())), new StayRules(clock),
                quoter, billing, refunds, clock);
        housekeeping = new HousekeepingService(rooms, clock);
        serviceOrders = new ServiceOrderService(bookings, billing, clock);
        reviews = new ReviewService(bookings, clock);
        waitlist = new Waitlist(events, clock);
        audit = new AuditLog(clock);
        reports = new ReportService(rooms, bookings);

        // 5. Observers of domain events.
        events.subscribe(new EmailNotifier(new ConsoleEmailSender(out), guests));
        events.subscribe(new SmsNotifier((phone, text) -> out.println("[SMS to " + phone + "] " + text), guests));
        events.subscribe(housekeeping);
        events.subscribe(waitlist);
        events.subscribe(audit);
    }

    /**
     * The pricing chain, innermost first: base rate -> peak season % -> weekend % -> busy-hotel %
     * -> festival fixed premium. Percentages compound; the festival premium is added last so it is
     * never multiplied (DecoratorOrderTest shows why the order matters).
     */
    public static PricingPolicy pricingChain(BaseRatePricing base, SeasonCalendar calendar,
                                             OccupancyRateProvider occupancy) {
        PricingPolicy seasonal = new SeasonalPricing(base, calendar);
        PricingPolicy weekend = new WeekendSurcharge(seasonal);
        PricingPolicy busy = new OccupancyPricing(weekend, occupancy);
        return new FestivalPricing(busy, calendar);
    }

    public static SeasonCalendar defaultCalendar() {
        List<DateRange> peakSeasons = List.of(
                DateRange.of(LocalDate.of(2026, 12, 20), LocalDate.of(2027, 1, 5)),   // winter holidays
                DateRange.of(LocalDate.of(2027, 5, 1), LocalDate.of(2027, 6, 1)),     // summer vacation
                DateRange.of(LocalDate.of(2027, 12, 20), LocalDate.of(2028, 1, 5)));
        Map<LocalDate, Money> festivals = Map.of(
                LocalDate.of(2026, 12, 25), Money.rupees(1_500),   // Christmas
                LocalDate.of(2026, 12, 31), Money.rupees(2_500),   // New Year's Eve
                LocalDate.of(2027, 1, 26), Money.rupees(1_000),    // Republic Day
                LocalDate.of(2027, 8, 15), Money.rupees(1_000),    // Independence Day
                LocalDate.of(2027, 12, 25), Money.rupees(1_500));
        return new SeasonCalendar(peakSeasons, festivals);
    }

    public static List<Staff> defaultStaff() {
        return List.of(new Staff(StaffId.of("S-01"), "Priya Sharma", Role.RECEPTIONIST),
                new Staff(StaffId.of("S-02"), "Meena Pillai", Role.HOUSEKEEPER),
                new Staff(StaffId.of("S-03"), "Arjun Mehta", Role.MANAGER));
    }

    /** Adds the demo data (see SeedData). */
    public void seedIfEmpty() {
        SeedData.seedIfEmpty(rooms, guests, coupons, clock);
    }

    /** Starts the background jobs on a small thread pool. */
    public void startBackgroundJobs() {
        scheduler = Executors.newScheduledThreadPool(2);
        new HoldExpiryJob(bookingService).scheduleOn(scheduler, Duration.ofSeconds(30));
        new NoShowJob(bookingService).scheduleOn(scheduler, Duration.ofHours(1));
        if (outboxJob != null) {
            outboxJob.scheduleOn(scheduler, Duration.ofSeconds(2));
        }
    }

    public void shutdown() {
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }
}
