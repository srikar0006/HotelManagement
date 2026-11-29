package com.hotel.pricing;

import com.hotel.common.DateRange;
import com.hotel.common.Money;
import com.hotel.common.NotFoundException;
import com.hotel.guest.GuestId;
import com.hotel.guest.LoyaltyTier;
import com.hotel.pricing.discount.Coupon;
import com.hotel.pricing.discount.CouponRepository;
import com.hotel.pricing.discount.DiscountContext;
import com.hotel.pricing.discount.DiscountStackingRule;
import com.hotel.pricing.tax.TaxPolicy;
import com.hotel.room.RoomType;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Puts the three pricing steps together: nightly prices, then discounts, then tax.
 * Keeps BookingService small (it asks for a quote instead of doing price maths itself).
 */
public final class PriceQuoter {

    private final StayPriceCalculator calculator;
    private final DiscountStackingRule stackingRule;
    private final TaxPolicy taxPolicy;
    private final CouponRepository coupons;
    private final OccupancyRateProvider occupancy;
    private final Clock clock;

    public PriceQuoter(StayPriceCalculator calculator, DiscountStackingRule stackingRule, TaxPolicy taxPolicy,
                       CouponRepository coupons, OccupancyRateProvider occupancy, Clock clock) {
        this.calculator = Objects.requireNonNull(calculator);
        this.stackingRule = Objects.requireNonNull(stackingRule);
        this.taxPolicy = Objects.requireNonNull(taxPolicy);
        this.coupons = Objects.requireNonNull(coupons);
        this.occupancy = Objects.requireNonNull(occupancy);
        this.clock = Objects.requireNonNull(clock);
    }

    /**
     * Prices a stay for a guest.
     *
     * @param extraGuests paying guests above the room type's base occupancy
     * @param couponCode  a coupon code, or "" for none
     */
    public PriceQuote quote(GuestId guest, LoyaltyTier tier, RoomType type, int extraGuests,
                            DateRange stay, String couponCode) {
        // Step 1: price every night (base + surcharge decorators + extra guests).
        List<NightPrice> nights = calculator.priceNights(type, extraGuests, stay);
        Money subtotal = StayPriceCalculator.sum(nights);
        Money baseTotal = nights.stream().map(NightPrice::baseRate).reduce(Money.ZERO, Money::plus);

        // Step 2: best % discount + optional coupon, within the 50% floor.
        DiscountContext context = new DiscountContext(stay, clock.instant(), clock.getZone(), tier,
                occupancy.occupancyPercent(stay.checkIn()));
        Coupon coupon = findCoupon(couponCode);
        DiscountStackingRule.Outcome discount =
                stackingRule.apply(subtotal, baseTotal, context, coupon, guest, LocalDate.now(clock));

        // Step 3: GST per night on the discounted nightly prices.
        List<Money> nightTotals = nights.stream().map(NightPrice::total).toList();
        Money tax = taxPolicy.taxForStay(nightTotals, discount.total());

        return new PriceQuote(type, stay, nights, discount, tax);
    }

    private Coupon findCoupon(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        return coupons.findByCode(code).orElseThrow(() -> new NotFoundException("Unknown coupon code " + code));
    }
}
