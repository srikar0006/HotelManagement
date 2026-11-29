package com.hotel.pricing.discount;

import com.hotel.booking.TestData;
import com.hotel.common.DateRange;
import com.hotel.common.Money;
import com.hotel.common.Percentage;
import com.hotel.guest.GuestId;
import com.hotel.guest.LoyaltyTier;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the discount rules and how they stack: best single %, one coupon, never below the 50% floor. */
class DiscountStackingTest {

    private static final GuestId GUEST = GuestId.of("G1");
    private static final LocalDate FAR_FUTURE = LocalDate.of(2030, 1, 1);

    private final DiscountStackingRule rule = DiscountStackingRule.standard();

    private DiscountContext context(DateRange stay, LoyaltyTier tier, int occupancy) {
        return new DiscountContext(stay, TestData.NOW, TestData.HOTEL_ZONE, tier, occupancy);
    }

    // ---- individual discounts --------------------------------------------------------

    @Test
    void earlyBirdNeedsThirtyDays() {
        Discount earlyBird = new EarlyBirdDiscount();
        assertEquals(Percentage.ZERO, earlyBird.percentFor(context(TestData.stay(29, 1), LoyaltyTier.NONE, 0)));
        assertEquals(Percentage.of(10), earlyBird.percentFor(context(TestData.stay(30, 1), LoyaltyTier.NONE, 0)));
    }

    @Test
    void lastMinuteNeedsUnder24HoursAndQuietHotel() {
        Discount lastMinute = new LastMinuteDiscount();
        // Now is 10:00 on the 10th. Check-in today at 14:00 = 4 hours away.
        assertEquals(Percentage.of(15), lastMinute.percentFor(context(TestData.stay(0, 1), LoyaltyTier.NONE, 49)));
        assertEquals(Percentage.ZERO, lastMinute.percentFor(context(TestData.stay(0, 1), LoyaltyTier.NONE, 50)));
        // Check-in tomorrow at 14:00 = 28 hours away.
        assertEquals(Percentage.ZERO, lastMinute.percentFor(context(TestData.stay(1, 1), LoyaltyTier.NONE, 0)));
    }

    @Test
    void longStayNeedsSevenNights() {
        Discount longStay = new LongStayDiscount();
        assertEquals(Percentage.ZERO, longStay.percentFor(context(TestData.stay(5, 6), LoyaltyTier.NONE, 60)));
        assertEquals(Percentage.of(10), longStay.percentFor(context(TestData.stay(5, 7), LoyaltyTier.NONE, 60)));
    }

    @Test
    void loyaltyPercentByTier() {
        Discount loyalty = new LoyaltyDiscount();
        DateRange stay = TestData.stay(5, 1);
        assertEquals(Percentage.ZERO, loyalty.percentFor(context(stay, LoyaltyTier.NONE, 60)));
        assertEquals(Percentage.of(5), loyalty.percentFor(context(stay, LoyaltyTier.SILVER, 60)));
        assertEquals(Percentage.of(10), loyalty.percentFor(context(stay, LoyaltyTier.GOLD, 60)));
        assertEquals(Percentage.of(15), loyalty.percentFor(context(stay, LoyaltyTier.PLATINUM, 60)));
    }

    // ---- stacking ----------------------------------------------------------------------

    @Test
    void onlyTheBestPercentageDiscountApplies() {
        // Early bird (10%) + long stay (10%) + PLATINUM (15%) all apply: only 15% is used, NOT 35%.
        DiscountContext ctx = context(TestData.stay(40, 7), LoyaltyTier.PLATINUM, 60);
        DiscountStackingRule.Outcome outcome = rule.apply(Money.rupees(10_000), Money.rupees(10_000), ctx, null, GUEST, TestData.TODAY);

        assertEquals("Loyalty", outcome.discountName());
        assertEquals(Money.rupees(1_500), outcome.total());
    }

    @Test
    void noDiscountWhenNothingApplies() {
        DiscountContext ctx = context(TestData.stay(5, 1), LoyaltyTier.NONE, 60);
        DiscountStackingRule.Outcome outcome = rule.apply(Money.rupees(4_000), Money.rupees(4_000), ctx, null, GUEST, TestData.TODAY);
        assertEquals(Money.ZERO, outcome.total());
        assertEquals("No discount", outcome.description());
    }

    @Test
    void oneCouponIsAddedOnTopOfBestPercent() {
        Coupon coupon = Coupon.create("SAVE500", Money.rupees(500), Money.ZERO, FAR_FUTURE);
        DiscountContext ctx = context(TestData.stay(5, 1), LoyaltyTier.GOLD, 60);
        DiscountStackingRule.Outcome outcome = rule.apply(Money.rupees(4_000), Money.rupees(4_000), ctx, coupon, GUEST, TestData.TODAY);

        assertEquals(Money.rupees(400), outcome.percentAmount());
        assertEquals(Money.rupees(500), outcome.couponAmount());
        assertEquals(Money.rupees(900), outcome.total());
    }

    @Test
    void discountNeverGoesBelowHalfOfBasePrice() {
        // Base ₹4,000, PLATINUM 15% = ₹600 + coupon ₹3,000 = ₹3,600 wanted. Floor = ₹2,000 -> at most ₹2,000 off.
        Coupon big = Coupon.create("BIG3000", Money.rupees(3_000), Money.ZERO, FAR_FUTURE);
        DiscountContext ctx = context(TestData.stay(5, 1), LoyaltyTier.PLATINUM, 60);
        Money subtotal = Money.rupees(4_000);
        DiscountStackingRule.Outcome outcome = rule.apply(subtotal, subtotal, ctx, big, GUEST, TestData.TODAY);

        assertEquals(Money.rupees(2_000), outcome.total());
        assertEquals(Money.rupees(600), outcome.percentAmount(), "the % discount is kept, the coupon shrinks");
        assertTrue(outcome.cappedByFloor());
        DiscountStackingRule.checkInvariants(subtotal, subtotal, outcome);
    }

    @Test
    void floorIsMeasuredAgainstBaseNotSubtotal() {
        // Surcharges raise the subtotal to ₹6,000 but base is ₹4,000 -> floor ₹2,000 -> up to ₹4,000 off.
        Coupon big = Coupon.create("BIG3000", Money.rupees(3_000), Money.ZERO, FAR_FUTURE);
        DiscountContext ctx = context(TestData.stay(5, 1), LoyaltyTier.NONE, 60);
        DiscountStackingRule.Outcome outcome = rule.apply(Money.rupees(6_000), Money.rupees(4_000), ctx, big, GUEST, TestData.TODAY);
        assertEquals(Money.rupees(3_000), outcome.total());
        assertFalse(outcome.cappedByFloor());
    }

    @Test
    void couponNeverExceedsSubtotal() {
        // With an absurdly low base (floor ₹0) the coupon still cannot make the price negative.
        Coupon huge = Coupon.create("HUGE", Money.rupees(50_000), Money.ZERO, FAR_FUTURE);
        DiscountContext ctx = context(TestData.stay(5, 1), LoyaltyTier.NONE, 60);
        DiscountStackingRule.Outcome outcome = rule.apply(Money.rupees(1_000), Money.ZERO, ctx, huge, GUEST, TestData.TODAY);
        assertEquals(Money.rupees(1_000), outcome.total());
    }
}
