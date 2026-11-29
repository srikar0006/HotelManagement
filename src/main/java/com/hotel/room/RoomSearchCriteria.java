package com.hotel.room;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;

import java.util.Set;

/**
 * What a guest is looking for: dates, number of guests, optional room type, amenities and extra bed.
 * A null roomType means "any type".
 */
public record RoomSearchCriteria(DateRange stay, int guests, RoomType roomType, Set<Amenity> amenities,
                                 boolean extraBed) {

    public RoomSearchCriteria {
        if (stay == null) {
            throw new DomainException("Search needs dates");
        }
        // Invariant: a search is always for at least one guest
        if (guests < 1) {
            throw new DomainException("Search must be for at least 1 guest, got " + guests);
        }
        amenities = (amenities == null) ? Set.of() : Set.copyOf(amenities);
    }

    /** Search any room type, no amenity requirements, no extra bed. */
    public static RoomSearchCriteria anyType(DateRange stay, int guests) {
        return new RoomSearchCriteria(stay, guests, null, Set.of(), false);
    }

    /** Search a specific room type, no amenity requirements, no extra bed. */
    public static RoomSearchCriteria ofType(DateRange stay, int guests, RoomType type) {
        return new RoomSearchCriteria(stay, guests, type, Set.of(), false);
    }

    /** The same search but for a different room type (used when looking for an upgrade). */
    public RoomSearchCriteria withRoomType(RoomType type) {
        return new RoomSearchCriteria(stay, guests, type, amenities, extraBed);
    }

    /**
     * True if the room's type, capacity, amenities and maintenance plan fit this search.
     * Whether the room is already booked is checked by the booking package, not here.
     */
    public boolean matches(Room room) {
        RoomType type = room.type();
        boolean typeOk = roomType == null || type == roomType;
        boolean bedOk = !extraBed || type.extraBedAllowed();
        int capacity = type.maxOccupancy() + (extraBed ? 1 : 0);
        boolean sizeOk = capacity >= guests;
        boolean amenitiesOk = room.hasAllAmenities(amenities);
        boolean notBlocked = !room.isBlockedDuring(stay);
        return typeOk && bedOk && sizeOk && amenitiesOk && notBlocked;
    }
}
