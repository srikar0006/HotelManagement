package com.hotel.guest;

import com.hotel.common.DomainException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;

/**
 * A registered hotel guest who can make bookings.
 * Every guest was an adult when registered, so they can always be the main guest of a booking.
 */
public final class Guest {

    public static final int MINIMUM_AGE = 18;

    private final GuestId id;
    private final String name;
    private final LocalDate dateOfBirth;
    private final LocalDate registeredOn;
    private final IdProof idProof;
    private Email email;
    private PhoneNumber phone;
    private LoyaltyTier tier;
    private boolean blacklisted;
    private String blacklistReason;

    /** Full constructor, also used when loading a guest from a database. */
    public Guest(GuestId id, String name, Email email, PhoneNumber phone, LocalDate dateOfBirth,
                 IdProof idProof, LocalDate registeredOn, LoyaltyTier tier) {
        this.id = Objects.requireNonNull(id, "id");
        this.email = Objects.requireNonNull(email, "email");
        this.phone = Objects.requireNonNull(phone, "phone");
        this.dateOfBirth = Objects.requireNonNull(dateOfBirth, "dateOfBirth");
        this.idProof = Objects.requireNonNull(idProof, "idProof");
        this.registeredOn = Objects.requireNonNull(registeredOn, "registeredOn");
        this.tier = Objects.requireNonNull(tier, "tier");

        // Invariant: a guest always has a real name
        if (name == null || name.isBlank()) {
            throw new DomainException("Guest name cannot be blank");
        }
        this.name = name.trim();

        // Invariant: a guest was at least 18 years old on the day they registered
        if (ageOn(registeredOn) < MINIMUM_AGE) {
            throw new DomainException("Guest must be at least " + MINIMUM_AGE + " to register, but is "
                    + ageOn(registeredOn));
        }
    }

    /** Registers a brand-new guest today (as told by the clock) with no loyalty tier. */
    public static Guest register(GuestId id, String name, Email email, PhoneNumber phone,
                                 LocalDate dateOfBirth, IdProof idProof, Clock clock) {
        return new Guest(id, name, email, phone, dateOfBirth, idProof, LocalDate.now(clock), LoyaltyTier.NONE);
    }

    // ---- behaviour ---------------------------------------------------------

    /** Moves the guest to a higher loyalty tier. */
    public void upgradeTier(LoyaltyTier newTier) {
        Objects.requireNonNull(newTier, "newTier");
        // Invariant: a loyalty tier can only go up, never down or sideways
        if (!newTier.isHigherThan(tier)) {
            throw new DomainException("Loyalty tier can only go up: cannot move from " + tier + " to " + newTier);
        }
        tier = newTier;
    }

    /** Bans the guest from making new bookings. */
    public void blacklist(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new DomainException("A reason is required to blacklist a guest");
        }
        if (blacklisted) {
            throw new DomainException("Guest " + id + " is already blacklisted");
        }
        blacklisted = true;
        blacklistReason = reason;
    }

    /** Lifts a ban. */
    public void removeFromBlacklist() {
        if (!blacklisted) {
            throw new DomainException("Guest " + id + " is not blacklisted");
        }
        blacklisted = false;
        blacklistReason = null;
    }

    public void changeContactDetails(Email newEmail, PhoneNumber newPhone) {
        this.email = Objects.requireNonNull(newEmail, "newEmail");
        this.phone = Objects.requireNonNull(newPhone, "newPhone");
    }

    // ---- queries -------------------------------------------------------------

    /** Blacklisted guests cannot book. */
    public boolean canBook() {
        return !blacklisted;
    }

    /** Age in whole years on the given date. */
    public int ageOn(LocalDate date) {
        return Period.between(dateOfBirth, date).getYears();
    }

    public GuestId id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Email email() {
        return email;
    }

    public PhoneNumber phone() {
        return phone;
    }

    public LocalDate dateOfBirth() {
        return dateOfBirth;
    }

    public LocalDate registeredOn() {
        return registeredOn;
    }

    public IdProof idProof() {
        return idProof;
    }

    public LoyaltyTier tier() {
        return tier;
    }

    public boolean isBlacklisted() {
        return blacklisted;
    }

    /** The reason for the ban, or an empty string if the guest is not blacklisted. */
    public String blacklistReason() {
        return blacklisted ? blacklistReason : "";
    }

    // ---- identity ------------------------------------------------------------

    /** Two Guest objects are the same guest if they have the same ID. */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Guest other)) return false;
        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Guest " + name + " (" + id + ", " + tier + ")";
    }
}
