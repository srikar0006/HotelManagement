package com.hotel.guest;

import com.hotel.common.DomainException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the Guest entity: adult only, loyalty only goes up, blacklist, identity by ID. */
class GuestTest {

    // "Today" is fixed at 1 June 2027 so age checks never depend on when the test runs.
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-06-01T10:00:00Z"), ZoneId.of("Asia/Kolkata"));
    private static final Email EMAIL = Email.of("asha@example.com");
    private static final PhoneNumber PHONE = PhoneNumber.of("9876543210");
    private static final IdProof AADHAAR = IdProof.of(IdProof.Type.AADHAAR, "123456789012");

    private Guest guestBornOn(LocalDate dateOfBirth) {
        return Guest.register(GuestId.of("G1"), "Asha Rao", EMAIL, PHONE, dateOfBirth, AADHAAR, CLOCK);
    }

    private Guest adult() {
        return guestBornOn(LocalDate.of(1990, 3, 15));
    }

    @Test
    void underageGuestCannotBeCreated() {
        // Turns 18 tomorrow, so is still 17 today.
        assertThrows(DomainException.class, () -> guestBornOn(LocalDate.of(2009, 6, 2)));
    }

    @Test
    void guestTurning18TodayIsAllowed() {
        Guest guest = guestBornOn(LocalDate.of(2009, 6, 1));
        assertEquals(18, guest.ageOn(LocalDate.now(CLOCK)));
    }

    @Test
    void birthDateInFutureIsRejected() {
        assertThrows(DomainException.class, () -> guestBornOn(LocalDate.of(2030, 1, 1)));
    }

    @Test
    void blankNameIsRejected() {
        assertThrows(DomainException.class, () -> Guest.register(GuestId.of("G1"), "  ", EMAIL, PHONE,
                LocalDate.of(1990, 1, 1), AADHAAR, CLOCK));
    }

    @Test
    void missingContactDetailsAreRejected() {
        assertThrows(NullPointerException.class, () -> Guest.register(GuestId.of("G1"), "Asha", null, PHONE,
                LocalDate.of(1990, 1, 1), AADHAAR, CLOCK));
    }

    @Test
    void newGuestHasNoTierAndCanBook() {
        Guest guest = adult();
        assertEquals(LoyaltyTier.NONE, guest.tier());
        assertTrue(guest.canBook());
    }

    @Test
    void tierCanGoUp() {
        Guest guest = adult();
        guest.upgradeTier(LoyaltyTier.SILVER);
        guest.upgradeTier(LoyaltyTier.PLATINUM);
        assertEquals(LoyaltyTier.PLATINUM, guest.tier());
    }

    @Test
    void tierCannotGoDownOrStayTheSame() {
        Guest guest = adult();
        guest.upgradeTier(LoyaltyTier.GOLD);
        assertThrows(DomainException.class, () -> guest.upgradeTier(LoyaltyTier.SILVER));
        assertThrows(DomainException.class, () -> guest.upgradeTier(LoyaltyTier.GOLD));
        assertEquals(LoyaltyTier.GOLD, guest.tier());
    }

    @Test
    void blacklistedGuestCannotBook() {
        Guest guest = adult();
        guest.blacklist("Damaged property");
        assertFalse(guest.canBook());
        assertEquals("Damaged property", guest.blacklistReason());
    }

    @Test
    void blacklistNeedsReasonAndCannotRepeat() {
        Guest guest = adult();
        assertThrows(DomainException.class, () -> guest.blacklist(""));
        guest.blacklist("Fraud");
        assertThrows(DomainException.class, () -> guest.blacklist("Again"));
    }

    @Test
    void removingFromBlacklistRestoresBooking() {
        Guest guest = adult();
        assertThrows(DomainException.class, guest::removeFromBlacklist);
        guest.blacklist("Unpaid bill");
        guest.removeFromBlacklist();
        assertTrue(guest.canBook());
        assertEquals("", guest.blacklistReason());
    }

    @Test
    void equalityUsesOnlyId() {
        Guest a = adult();
        Guest sameId = Guest.register(GuestId.of("G1"), "Someone Else", Email.of("x@y.com"), PHONE,
                LocalDate.of(1980, 1, 1), AADHAAR, CLOCK);
        Guest otherId = Guest.register(GuestId.of("G2"), "Asha Rao", EMAIL, PHONE,
                LocalDate.of(1990, 3, 15), AADHAAR, CLOCK);
        assertEquals(a, sameId);
        assertEquals(a.hashCode(), sameId.hashCode());
        assertNotEquals(a, otherId);
    }

    @Test
    void blankGuestIdCannotBeCreated() {
        assertThrows(DomainException.class, () -> GuestId.of(""));
    }
}
