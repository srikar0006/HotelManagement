package com.hotel.booking.waitlist;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.guest.GuestId;
import com.hotel.notification.DomainEvent;
import com.hotel.notification.EventListener;
import com.hotel.notification.EventPublisher;
import com.hotel.notification.RoomReleased;
import com.hotel.notification.WaitlistSlotOpened;
import com.hotel.room.RoomType;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * First-come-first-served queue of guests waiting for sold-out dates. When a room is released,
 * the longest-waiting matching guest is told (WaitlistSlotOpened) and leaves the queue.
 */
public final class Waitlist implements EventListener {

    private final EventPublisher publisher;
    private final Clock clock;
    private final List<WaitlistEntry> entries = new ArrayList<>();

    public Waitlist(EventPublisher publisher, Clock clock) {
        this.publisher = Objects.requireNonNull(publisher);
        this.clock = Objects.requireNonNull(clock);
    }

    public synchronized WaitlistEntry join(GuestId guest, RoomType type, DateRange stay) {
        WaitlistEntry entry = new WaitlistEntry(guest, type, stay, clock.instant());
        // Invariant: a guest is on the list at most once for the same type and dates
        if (entries.stream().anyMatch(existing -> existing.sameRequestAs(entry))) {
            throw new DomainException("Guest " + guest + " is already waiting for a " + type + " on " + stay);
        }
        entries.add(entry);
        return entry;
    }

    @Override
    public void on(DomainEvent event) {
        if (event instanceof RoomReleased released) {
            offerSlot(released.roomType(), released.stay());
        }
    }

    private void offerSlot(RoomType type, DateRange freedStay) {
        Optional<WaitlistEntry> first;
        synchronized (this) {
            first = entries.stream()
                    .filter(entry -> entry.roomType() == type && entry.stay().overlaps(freedStay))
                    .findFirst();
            first.ifPresent(entries::remove);
        }
        // Publish outside the lock so listeners never run while we hold it.
        first.ifPresent(entry -> publisher.publish(
                new WaitlistSlotOpened(entry.guestId(), entry.roomType(), entry.stay(), clock.instant())));
    }

    public synchronized List<WaitlistEntry> entries() {
        return List.copyOf(entries);
    }
}
