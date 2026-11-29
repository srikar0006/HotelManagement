package com.hotel.booking;

import com.hotel.TestHotel;
import com.hotel.billing.IdempotencyKey;
import com.hotel.billing.PaymentFailedException;
import com.hotel.billing.PaymentMethod;
import com.hotel.billing.PaymentSplit;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.common.NotFoundException;
import com.hotel.guest.Guest;
import com.hotel.infrastructure.payment.FakePaymentGateway;
import com.hotel.pricing.PriceQuote;
import com.hotel.pricing.discount.Coupon;
import com.hotel.room.Room;
import com.hotel.room.RoomStatus;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the BookingService flow end to end with in-memory repositories, real pricing and a fake gateway. */
class BookingServiceTest {

    private FakePaymentGateway gateway;
    private TestHotel hotel;
    private BookingService service;
    private Guest guest;
    private Room suite;

    @BeforeEach
    void setUp() {
        gateway = FakePaymentGateway.reliable();
        hotel = new TestHotel(TestData.CLOCK, gateway);
        service = hotel.bookingService;
        suite = hotel.addRoom(301, RoomType.SUITE);
        guest = hotel.addGuest("G1");
    }

    private BookingRequest suiteFromToday(int nights) {
        return BookingRequest.builder().guest(guest.id()).stay(TestData.stay(0, nights))
                .roomType(RoomType.SUITE).adults(2).build();
    }

    @Test
    void quoteForLastMinuteSuite() {
        // Sun 10 + Mon 11 Jan, weekdays: 2 x ₹9,000 = ₹18,000. Booked 4h before check-in in an
        // empty hotel -> last-minute 15% = ₹2,700 off -> ₹15,300. Each night ₹7,650 > ₹7,500 -> 18% GST.
        PriceQuote quote = service.quote(suiteFromToday(2));
        assertEquals(Money.rupees(18_000), quote.subtotal());
        assertEquals(Money.rupees(2_700), quote.discountTotal());
        assertEquals(Money.rupees(15_300), quote.preTaxTotal());
        assertEquals(Money.rupees(2_754), quote.tax());
        assertEquals(Money.rupees(18_054), quote.total());
    }

    @Test
    void bookingTakes30PercentDepositAndConfirms() {
        Booking booking = hotel.book(suiteFromToday(2));
        assertEquals(BookingStatus.CONFIRMED, booking.status());
        assertEquals(Money.rupees(18_054), booking.total());
        assertEquals(Money.ofPaise(541_620), hotel.billing.amountPaid(booking.id())); // 30% of ₹18,054
    }

    @Test
    void sameIdempotencyKeyGivesSameBookingAndNoSecondCharge() {
        IdempotencyKey key = IdempotencyKey.of("client-key-1");
        Booking first = service.book(suiteFromToday(1), PaymentMethod.UPI, key);
        Money captured = gateway.capturedTotal();

        Booking again = service.book(suiteFromToday(1), PaymentMethod.UPI, key);

        assertSame(first, again);
        assertEquals(captured, gateway.capturedTotal());
    }

    @Test
    void declinedDepositReleasesTheHold() {
        gateway.declineMethod(PaymentMethod.CARD);
        assertThrows(PaymentFailedException.class, () -> hotel.book(suiteFromToday(2)));

        Booking failed = hotel.bookings.findAll().get(0);
        assertEquals(BookingStatus.CANCELLED, failed.status());
        assertTrue(failed.hold().isReleased(), "compensation: hold must be released");

        // The room is free again, so another payment method works.
        Booking retry = service.book(suiteFromToday(2), PaymentMethod.UPI, IdempotencyKey.random());
        assertEquals(BookingStatus.CONFIRMED, retry.status());
    }

    @Test
    void fullStayWithBalancePayment() {
        Booking booking = hotel.book(suiteFromToday(2));
        service.checkIn(booking.id());
        assertEquals(RoomStatus.OCCUPIED, suite.status());

        assertThrows(DomainException.class, () -> service.checkOut(booking.id()), "balance still due");

        Money due = hotel.billing.balanceDue(booking.id());
        hotel.billing.pay(booking.id(), PaymentSplit.single(PaymentMethod.CASH, due), IdempotencyKey.random());
        service.checkOut(booking.id());

        assertEquals(BookingStatus.CHECKED_OUT, booking.status());
        assertEquals(RoomStatus.DIRTY, suite.status());
        assertTrue(hotel.billing.invoice(booking.id()).orElseThrow().isFinal());
    }

    @Test
    void secondOverlappingBookingIsRefused() {
        hotel.book(suiteFromToday(2));
        assertThrows(DomainException.class, () -> hotel.book(suiteFromToday(1)));
    }

    @Test
    void cancelledBookingFreesTheRoom() {
        Booking first = hotel.book(suiteFromToday(2));
        service.cancel(first.id(), "plans changed");
        Booking second = hotel.book(suiteFromToday(2));
        assertEquals(BookingStatus.CONFIRMED, second.status());
    }

    @Test
    void blacklistedGuestCannotBook() {
        guest.blacklist("unpaid bill");
        assertThrows(DomainException.class, () -> hotel.book(suiteFromToday(1)));
    }

    @Test
    void dirtyRoomCannotBeCheckedInto() {
        suite.occupy();
        suite.markDirty();
        Booking booking = hotel.book(suiteFromToday(1));
        assertThrows(DomainException.class, () -> service.checkIn(booking.id()));
        assertEquals(BookingStatus.CONFIRMED, booking.status(), "booking must be unchanged after a failed check-in");
    }

    @Test
    void couponIsUsedOnlyOncePerGuest() {
        hotel.coupons.save(Coupon.create("WELCOME500", Money.rupees(500), Money.rupees(1_000), LocalDate.of(2027, 12, 31)));
        BookingRequest withCoupon = BookingRequest.builder().guest(guest.id()).stay(TestData.stay(39, 1))
                .roomType(RoomType.SUITE).coupon("welcome500").build();

        Booking first = hotel.book(withCoupon);
        // Early bird 10% of ₹9,000 = ₹900, plus ₹500 coupon -> ₹7,600 before tax.
        assertEquals(Money.rupees(7_600), first.roomCharge());

        BookingRequest again = BookingRequest.builder().guest(guest.id()).stay(TestData.stay(50, 1))
                .roomType(RoomType.SUITE).coupon("WELCOME500").build();
        assertThrows(DomainException.class, () -> hotel.book(again));
    }

    @Test
    void unknownBookingIsNotFound() {
        assertThrows(NotFoundException.class, () -> service.find(BookingId.of("nope")));
    }
}
