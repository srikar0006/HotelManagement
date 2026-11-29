package com.hotel.booking;

import com.hotel.common.DomainException;
import com.hotel.room.RoomType;

import java.util.List;

/**
 * Who is staying in one room: number of adults, each child's age, and whether an extra bed is wanted.
 * Ages are kept (not just a count) because children under 6 stay free.
 */
public record Occupancy(int adults, List<Integer> childAges, boolean extraBed) {

    public static final int FREE_CHILD_AGE_LIMIT = 6;
    public static final int ADULT_AGE = 18;

    public Occupancy {
        // Invariant: every room has at least one adult
        if (adults < 1) {
            throw new DomainException("At least 1 adult is required, got " + adults);
        }
        childAges = (childAges == null) ? List.of() : List.copyOf(childAges);
        // Invariant: every child's age is between 0 and 17
        for (int age : childAges) {
            if (age < 0 || age >= ADULT_AGE) {
                throw new DomainException("Child age must be 0-17, got " + age);
            }
        }
    }

    public static Occupancy adults(int adults) {
        return new Occupancy(adults, List.of(), false);
    }

    public int children() {
        return childAges.size();
    }

    public int totalGuests() {
        return adults + children();
    }

    /** Guests who pay: all adults plus children aged 6 and over. */
    public int payingGuests() {
        int payingChildren = (int) childAges.stream().filter(age -> age >= FREE_CHILD_AGE_LIMIT).count();
        return adults + payingChildren;
    }

    /** Paying guests above the room type's base occupancy; each costs extra per night. */
    public int extraGuestsFor(RoomType type) {
        return Math.max(0, payingGuests() - type.baseOccupancy());
    }

    /** True if these guests may stay in a room of this type. */
    public boolean fitsIn(RoomType type) {
        if (extraBed && !type.extraBedAllowed()) {
            return false;
        }
        int capacity = type.maxOccupancy() + (extraBed ? 1 : 0);
        return totalGuests() <= capacity;
    }

    /** Throws DomainException explaining why the guests do not fit. */
    public void checkFitsIn(RoomType type) {
        if (extraBed && !type.extraBedAllowed()) {
            throw new DomainException("An extra bed is only possible in DOUBLE or SUITE rooms, not " + type);
        }
        // Invariant: adults + children never exceed the room's maximum occupancy (+1 with an extra bed)
        if (!fitsIn(type)) {
            throw new DomainException(totalGuests() + " guests do not fit in a " + type + " room");
        }
    }

    @Override
    public String toString() {
        return adults + " adult(s), " + children() + " child(ren)" + (extraBed ? ", extra bed" : "");
    }
}
