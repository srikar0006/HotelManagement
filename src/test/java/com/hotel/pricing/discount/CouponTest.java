package com.hotel.pricing.discount;

import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.guest.GuestId;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests Coupon: valid code, positive value, expiry, minimum spend, single use per guest. */
class CouponTest {

    private static final LocalDate EXPIRY = LocalDate.of(2027, 3, 31);
    private static final GuestId ASHA = GuestId.of("G1");
    private static final GuestId RAVI = GuestId.of("G2");

    private Coupon coupon() {
        return Coupon.create("welcome500", Money.rupees(500), Money.rupees(3_000), EXPIRY);
    }

    @Test
    void invalidCouponsCannotBeCreated() {
        assertThrows(DomainException.class, () -> Coupon.create("AB", Money.rupees(1), Money.ZERO, EXPIRY));
        assertThrows(DomainException.class, () -> Coupon.create("BAD CODE", Money.rupees(1), Money.ZERO, EXPIRY));
        assertThrows(DomainException.class, () -> Coupon.create("FREE", Money.ZERO, Money.ZERO, EXPIRY));
    }

    @Test
    void codeIsUpperCased() {
        assertEquals("WELCOME500", coupon().code());
    }

    @Test
    void usableOnLastDayButNotAfter() {
        assertDoesNotThrow(() -> coupon().checkUsable(ASHA, Money.rupees(3_000), EXPIRY));
        assertThrows(DomainException.class, () -> coupon().checkUsable(ASHA, Money.rupees(3_000), EXPIRY.plusDays(1)));
    }

    @Test
    void minimumSpendIsEnforced() {
        assertFalse(coupon().isUsable(ASHA, Money.ofPaise(299_999), EXPIRY));
        assertTrue(coupon().isUsable(ASHA, Money.rupees(3_000), EXPIRY));
    }

    @Test
    void eachGuestCanUseItOnce() {
        Coupon coupon = coupon();
        coupon.redeem(ASHA);
        assertThrows(DomainException.class, () -> coupon.redeem(ASHA));
        assertThrows(DomainException.class, () -> coupon.checkUsable(ASHA, Money.rupees(5_000), EXPIRY));
        // A different guest may still use it.
        assertDoesNotThrow(() -> coupon.redeem(RAVI));
    }
}
