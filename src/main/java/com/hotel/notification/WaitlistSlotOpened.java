package com.hotel.notification;

import com.hotel.common.DateRange;
import com.hotel.guest.GuestId;
import com.hotel.room.RoomType;

import java.time.Instant;
import java.util.Objects;

/**
 * A guest on the waitlist can now try to book: a room of their type came free for their dates.
 */
public record WaitlistSlotOpened(GuestId guestId, RoomType roomType, DateRange stay, Instant occurredAt)
        implements DomainEvent {

    public WaitlistSlotOpened {
        Objects.requireNonNull(guestId);
        Objects.requireNonNull(roomType);
        Objects.requireNonNull(stay);
        Objects.requireNonNull(occurredAt);
    }
}
