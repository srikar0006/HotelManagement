package com.hotel.notification;

import com.hotel.common.DateRange;
import com.hotel.room.RoomId;
import com.hotel.room.RoomType;

import java.time.Instant;
import java.util.Objects;

/**
 * A room became free again for some dates (after a cancellation or no-show). The waitlist listens.
 */
public record RoomReleased(RoomId roomId, RoomType roomType, DateRange stay, Instant occurredAt)
        implements DomainEvent {

    public RoomReleased {
        Objects.requireNonNull(roomId);
        Objects.requireNonNull(roomType);
        Objects.requireNonNull(stay);
        Objects.requireNonNull(occurredAt);
    }
}
