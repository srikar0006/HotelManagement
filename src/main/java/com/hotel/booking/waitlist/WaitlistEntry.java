package com.hotel.booking.waitlist;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.guest.GuestId;
import com.hotel.room.RoomType;

import java.time.Instant;

/**
 * A guest waiting for a room type on certain dates that were sold out.
 */
public record WaitlistEntry(GuestId guestId, RoomType roomType, DateRange stay, Instant joinedAt) {

    public WaitlistEntry {
        // Invariant: an entry always says who, which room type, when, and since when
        if (guestId == null || roomType == null || stay == null || joinedAt == null) {
            throw new DomainException("A waitlist entry needs a guest, room type, stay and join time");
        }
    }

    /** True if this entry is for the same guest, type and dates (i.e. a duplicate). */
    public boolean sameRequestAs(WaitlistEntry other) {
        return guestId.equals(other.guestId) && roomType == other.roomType && stay.equals(other.stay);
    }
}
