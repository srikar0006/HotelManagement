package com.hotel.notification;

import java.time.Instant;

/**
 * Something important that happened in the hotel. Sealed: the compiler knows every kind of event,
 * so listeners and the outbox serializer can handle them all.
 */
public sealed interface DomainEvent
        permits BookingConfirmed, BookingCancelled, CheckedOut, NoShowMarked, RoomReleased, WaitlistSlotOpened {

    Instant occurredAt();

    /** Short name such as "BookingConfirmed", used in logs and in the outbox table. */
    default String type() {
        return getClass().getSimpleName();
    }
}
