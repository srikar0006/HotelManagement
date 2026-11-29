package com.hotel.common;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * An amount of Indian rupees stored as whole paise (1 rupee = 100 paise).
 * Using a long instead of double means there are never any rounding surprises.
 */
public record Money(long paise) implements Comparable<Money> {

    public static final Money ZERO = new Money(0);

    public Money {
        // Invariant: money is never negative (refunds and discounts are separate amounts, not negative money)
        if (paise < 0) {
            throw new DomainException("Money cannot be negative: " + paise + " paise");
        }
    }

    /** Creates money from whole rupees, e.g. rupees(2500) is ₹2,500.00. */
    public static Money rupees(long rupees) {
        return new Money(Math.multiplyExact(rupees, 100L));
    }

    /** Creates money from paise, e.g. ofPaise(150) is ₹1.50. */
    public static Money ofPaise(long paise) {
        return new Money(paise);
    }

    public Money plus(Money other) {
        return new Money(Math.addExact(paise, other.paise));
    }

    /** Subtracts; throws DomainException if the result would be negative. */
    public Money minus(Money other) {
        if (other.paise > paise) {
            throw new DomainException("Cannot subtract " + other + " from " + this);
        }
        return new Money(paise - other.paise);
    }

    public Money times(int factor) {
        if (factor < 0) {
            throw new DomainException("Cannot multiply money by a negative number: " + factor);
        }
        return new Money(Math.multiplyExact(paise, (long) factor));
    }

    /**
     * Returns the given percentage of this amount, rounded half up to the nearest paisa.
     * Example: 15% of ₹0.05 = 0.75 paise, which rounds up to 1 paisa.
     */
    public Money percent(int percent) {
        if (percent < 0) {
            throw new DomainException("Percent cannot be negative: " + percent);
        }
        // Adding 50 before dividing by 100 is "round half up" for non-negative numbers.
        long scaled = Math.multiplyExact(paise, (long) percent);
        return new Money((scaled + 50) / 100);
    }

    /**
     * Divides into an average, rounded half up to the paisa, e.g. ₹10.00 / 3 = ₹3.33.
     * For averages such as "revenue per night"; to SPLIT money exactly, use allocate().
     */
    public Money divide(int divisor) {
        if (divisor <= 0) {
            throw new DomainException("Can only divide money by a positive number, got " + divisor);
        }
        return new Money((paise + divisor / 2) / divisor);
    }

    /** This amount increased by a percentage, e.g. ₹100 plusPercent(20) = ₹120. */
    public Money plusPercent(int percent) {
        return plus(percent(percent));
    }

    /** This amount reduced by a percentage (0 to 100), e.g. ₹100 minusPercent(10) = ₹90. */
    public Money minusPercent(int percent) {
        if (percent > 100) {
            throw new DomainException("Cannot take away more than 100%: " + percent);
        }
        return minus(percent(percent));
    }

    /**
     * Splits this amount into equal parts that add up exactly to the original.
     * Leftover paise go one each to the first parts: ₹10.00 / 3 = ₹3.34, ₹3.33, ₹3.33.
     */
    public List<Money> allocate(int parts) {
        if (parts <= 0) {
            throw new DomainException("Must allocate into at least one part, got " + parts);
        }
        long share = paise / parts;
        long remainder = paise % parts;
        List<Money> result = new ArrayList<>();
        for (int i = 0; i < parts; i++) {
            long extra = (i < remainder) ? 1 : 0;
            result.add(new Money(share + extra));
        }
        return List.copyOf(result);
    }

    public boolean isGreaterThan(Money other) {
        return paise > other.paise;
    }

    public boolean isLessThan(Money other) {
        return paise < other.paise;
    }

    public boolean isZero() {
        return paise == 0;
    }

    /** Returns the smaller of the two amounts. */
    public static Money min(Money a, Money b) {
        return a.isLessThan(b) ? a : b;
    }

    /** Returns the larger of the two amounts. */
    public static Money max(Money a, Money b) {
        return a.isGreaterThan(b) ? a : b;
    }

    @Override
    public int compareTo(Money other) {
        return Long.compare(paise, other.paise);
    }

    /** Formats as rupees with thousands separators, e.g. "₹1,234.50". */
    @Override
    public String toString() {
        long rupees = paise / 100;
        long remainingPaise = paise % 100;
        return String.format(Locale.ROOT, "₹%,d.%02d", rupees, remainingPaise);
    }
}
