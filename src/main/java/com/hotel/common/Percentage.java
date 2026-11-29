package com.hotel.common;

/**
 * A whole-number percentage between 0 and 100, e.g. a 15% discount or a 20% surcharge.
 * Whole numbers keep percent maths exact; rounding happens only inside Money.
 */
public record Percentage(int value) implements Comparable<Percentage> {

    public static final Percentage ZERO = new Percentage(0);

    public Percentage {
        // Invariant: a percentage is always between 0 and 100 inclusive
        if (value < 0 || value > 100) {
            throw new DomainException("Percentage must be between 0 and 100, got " + value);
        }
    }

    public static Percentage of(int value) {
        return new Percentage(value);
    }

    /** Returns this percentage of the given amount (rounded half up). */
    public Money of(Money amount) {
        return amount.percent(value);
    }

    public boolean isGreaterThan(Percentage other) {
        return value > other.value;
    }

    @Override
    public int compareTo(Percentage other) {
        return Integer.compare(value, other.value);
    }

    @Override
    public String toString() {
        return value + "%";
    }
}
