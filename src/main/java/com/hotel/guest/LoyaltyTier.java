package com.hotel.guest;

/**
 * Loyalty programme levels, from lowest to highest. The order of the constants matters.
 * Discount percentages live in the pricing package (LoyaltyDiscount), not here.
 */
public enum LoyaltyTier {
    NONE,
    SILVER,
    GOLD,
    PLATINUM;

    public boolean isHigherThan(LoyaltyTier other) {
        return this.ordinal() > other.ordinal();
    }
}
