package com.hotel.pricing.discount;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.guest.GuestId;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * A promo code worth a fixed rupee amount, with an expiry date and a minimum spend.
 * Each guest may use a coupon only once.
 */
public final class Coupon {

    private final String code;
    private final Money amountOff;
    private final Money minimumSpend;
    private final LocalDate expiresOn;
    private final Set<GuestId> usedBy;

    public Coupon(String code, Money amountOff, Money minimumSpend, LocalDate expiresOn, Set<GuestId> usedBy) {
        Objects.requireNonNull(code, "code");
        this.code = code.trim().toUpperCase(Locale.ROOT);
        // Invariant: a coupon code is 3-20 letters or digits
        if (!this.code.matches("[A-Z0-9]{3,20}")) {
            throw new DomainException("Coupon code must be 3-20 letters/digits, got '" + code + "'");
        }
        this.amountOff = Objects.requireNonNull(amountOff, "amountOff");
        // Invariant: a coupon is always worth something
        if (amountOff.isZero()) {
            throw new DomainException("Coupon " + this.code + " must be worth more than ₹0");
        }
        this.minimumSpend = Objects.requireNonNull(minimumSpend, "minimumSpend");
        this.expiresOn = Objects.requireNonNull(expiresOn, "expiresOn");
        this.usedBy = new HashSet<>(Objects.requireNonNull(usedBy, "usedBy"));
    }

    /** A brand-new coupon that nobody has used yet. */
    public static Coupon create(String code, Money amountOff, Money minimumSpend, LocalDate expiresOn) {
        return new Coupon(code, amountOff, minimumSpend, expiresOn, Set.of());
    }

    /** Throws DomainException explaining why this guest cannot use the coupon on this order. */
    public void checkUsable(GuestId guest, Money orderAmount, LocalDate today) {
        if (today.isAfter(expiresOn)) {
            throw new DomainException("Coupon " + code + " expired on " + DateRange.format(expiresOn));
        }
        if (orderAmount.isLessThan(minimumSpend)) {
            throw new DomainException("Coupon " + code + " needs a minimum spend of " + minimumSpend);
        }
        if (usedBy.contains(guest)) {
            throw new DomainException("Coupon " + code + " has already been used by this guest");
        }
    }

    public boolean isUsable(GuestId guest, Money orderAmount, LocalDate today) {
        try {
            checkUsable(guest, orderAmount, today);
            return true;
        } catch (DomainException notUsable) {
            return false;
        }
    }

    /** Marks the coupon as used by this guest. */
    public void redeem(GuestId guest) {
        // Invariant: each guest uses a coupon at most once
        if (!usedBy.add(guest)) {
            throw new DomainException("Coupon " + code + " has already been used by this guest");
        }
    }

    public String code() {
        return code;
    }

    public Money amountOff() {
        return amountOff;
    }

    public Money minimumSpend() {
        return minimumSpend;
    }

    public LocalDate expiresOn() {
        return expiresOn;
    }

    public Set<GuestId> usedBy() {
        return Set.copyOf(usedBy);
    }

    /** Two coupons are the same if they have the same code. */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Coupon other)) return false;
        return code.equals(other.code);
    }

    @Override
    public int hashCode() {
        return code.hashCode();
    }

    @Override
    public String toString() {
        return "Coupon " + code + " (" + amountOff + " off, min " + minimumSpend + ", until " + DateRange.format(expiresOn) + ")";
    }
}
