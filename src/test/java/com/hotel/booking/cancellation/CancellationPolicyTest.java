package com.hotel.booking.cancellation;

import com.hotel.TestHotel;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.BookingStatus;
import com.hotel.booking.RatePlan;
import com.hotel.booking.TestData;
import com.hotel.common.Money;
import com.hotel.common.Percentage;
import com.hotel.guest.Guest;
import com.hotel.notification.BookingCancelled;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Tests refunds at 72h, 36h and 12h before check-in, the exact boundaries, and the full cancel flow. */
class CancellationPolicyTest {

    private final CancellationPolicy flexible = new FlexiblePolicy();
    private final CancellationPolicy nonRefundable = new NonRefundablePolicy();
    private final Money paid = Money.rupees(3_000);

    @Test
    void flexibleAt72HoursRefundsEverything() {
        assertEquals(Percentage.of(100), flexible.refundPercent(Duration.ofHours(72)));
        assertEquals(paid, flexible.refundFor(paid, Duration.ofHours(72)));
    }

    @Test
    void flexibleAt36HoursRefundsHalf() {
        assertEquals(Money.rupees(1_500), flexible.refundFor(paid, Duration.ofHours(36)));
    }

    @Test
    void flexibleAt12HoursRefundsNothing() {
        assertEquals(Money.ZERO, flexible.refundFor(paid, Duration.ofHours(12)));
    }

    @Test
    void boundaries() {
        assertEquals(Percentage.of(50), flexible.refundPercent(Duration.ofHours(48)), "exactly 48h is not 'more than 48h'");
        assertEquals(Percentage.of(100), flexible.refundPercent(Duration.ofHours(48).plusSeconds(1)));
        assertEquals(Percentage.of(50), flexible.refundPercent(Duration.ofHours(24)));
        assertEquals(Percentage.ZERO, flexible.refundPercent(Duration.ofHours(24).minusSeconds(1)));
        assertEquals(Percentage.ZERO, flexible.refundPercent(Duration.ofHours(-5)), "after check-in time");
    }

    @Test
    void nonRefundableNeverRefunds() {
        assertEquals(Money.ZERO, nonRefundable.refundFor(paid, Duration.ofHours(72)));
        assertEquals(Money.ZERO, nonRefundable.refundFor(paid, Duration.ofDays(300)));
    }

    @Test
    void planChoosesPolicy() {
        assertEquals("Flexible", CancellationPolicy.forPlan(RatePlan.FLEXIBLE).name());
        assertEquals("Non-refundable", CancellationPolicy.forPlan(RatePlan.NON_REFUNDABLE).name());
    }

    @Test
    void cancellingThreeDaysAheadRefundsTheWholeDeposit() {
        TestHotel hotel = new TestHotel();
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        // Now is 10:00 on the 10th; check-in on the 13th at 14:00 = 76 hours away.
        Booking booking = hotel.book(BookingRequest.builder().guest(guest.id()).stay(TestData.stay(3, 1))
                .roomType(RoomType.DOUBLE).build());
        Money deposit = hotel.billing.amountPaid(booking.id());

        hotel.bookingService.cancel(booking.id(), "change of plans");

        assertEquals(BookingStatus.CANCELLED, booking.status());
        assertEquals(Money.ZERO, hotel.billing.amountPaid(booking.id()), "all money returned");
        assertEquals(deposit, hotel.eventsOf(BookingCancelled.class).get(0).refund());
    }
}
