package com.hotel.pricing.discount;

import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.common.Percentage;
import com.hotel.guest.GuestId;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Decides the total discount: the single BEST percentage discount, plus at most one coupon.
 * The discount never exceeds the subtotal, and the price before tax never drops below 50% of base.
 */
public final class DiscountStackingRule {

    public static final int FLOOR_PERCENT_OF_BASE = 50;

    private final List<Discount> discounts;

    public DiscountStackingRule(List<Discount> discounts) {
        this.discounts = List.copyOf(discounts);
    }

    /** All four standard discounts. */
    public static DiscountStackingRule standard() {
        return new DiscountStackingRule(List.of(new EarlyBirdDiscount(), new LastMinuteDiscount(),
                new LongStayDiscount(), new LoyaltyDiscount()));
    }

    /** The result: which discount and coupon were used, and how much each took off. */
    public record Outcome(String discountName, Percentage percent, Money percentAmount,
                          String couponCode, Money couponAmount, boolean cappedByFloor) {

        public Outcome {
            Objects.requireNonNull(discountName);
            Objects.requireNonNull(percent);
            Objects.requireNonNull(percentAmount);
            Objects.requireNonNull(couponCode);
            Objects.requireNonNull(couponAmount);
        }

        public static Outcome none() {
            return new Outcome("", Percentage.ZERO, Money.ZERO, "", Money.ZERO, false);
        }

        public Money total() {
            return percentAmount.plus(couponAmount);
        }

        /** Human-readable summary, e.g. "Early bird 10% + coupon WELCOME500". */
        public String description() {
            String text = percentAmount.isZero() ? "" : discountName + " " + percent;
            if (!couponCode.isEmpty()) {
                text = text.isEmpty() ? "Coupon " + couponCode : text + " + coupon " + couponCode;
            }
            if (cappedByFloor) {
                text = text + " (capped at 50% of base price)";
            }
            return text.isEmpty() ? "No discount" : text;
        }
    }

    /**
     * Works out the discount.
     *
     * @param subtotal  price before discount (base + surcharges + extra guests)
     * @param baseTotal sum of plain base rates, used for the 50% floor
     * @param coupon    a coupon to apply, or null for none (it is checked here)
     */
    public Outcome apply(Money subtotal, Money baseTotal, DiscountContext context,
                         Coupon coupon, GuestId guest, LocalDate today) {
        Discount best = bestDiscount(context);
        Percentage percent = best == null ? Percentage.ZERO : best.percentFor(context);
        Money percentAmount = percent.of(subtotal);
        String name = best == null ? "" : best.name();

        Money couponAmount = Money.ZERO;
        String couponCode = "";
        if (coupon != null) {
            coupon.checkUsable(guest, subtotal, today);
            // Invariant: the total discount never exceeds the subtotal
            couponAmount = Money.min(coupon.amountOff(), subtotal.minus(percentAmount));
            couponCode = coupon.code();
        }

        // Invariant: the final pre-tax price is at least 50% of the base price
        Money floor = baseTotal.percent(FLOOR_PERCENT_OF_BASE);
        Money maxDiscount = subtotal.isGreaterThan(floor) ? subtotal.minus(floor) : Money.ZERO;
        Money wanted = percentAmount.plus(couponAmount);
        if (!wanted.isGreaterThan(maxDiscount)) {
            return new Outcome(name, percent, percentAmount, couponCode, couponAmount, false);
        }
        // Too much: keep the % discount as far as possible, shrink the coupon first.
        Money cappedPercent = Money.min(percentAmount, maxDiscount);
        Money cappedCoupon = maxDiscount.minus(cappedPercent);
        return new Outcome(name, percent, cappedPercent, couponCode, cappedCoupon, true);
    }

    /** The discount with the highest percentage for this context, or null if none applies. */
    private Discount bestDiscount(DiscountContext context) {
        return discounts.stream()
                .filter(discount -> discount.percentFor(context).value() > 0)
                .max(Comparator.comparing(discount -> discount.percentFor(context)))
                .orElse(null);
    }

    /** Throws if the discount would break the rules; used by tests and as a safety net. */
    public static void checkInvariants(Money subtotal, Money baseTotal, Outcome outcome) {
        if (outcome.total().isGreaterThan(subtotal)) {
            throw new DomainException("Discount " + outcome.total() + " exceeds subtotal " + subtotal);
        }
        if (subtotal.minus(outcome.total()).isLessThan(baseTotal.percent(FLOOR_PERCENT_OF_BASE))) {
            throw new DomainException("Price would drop below 50% of base " + baseTotal);
        }
    }
}
