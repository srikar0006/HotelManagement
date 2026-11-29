package com.hotel.notification;

import com.hotel.common.DateRange;
import com.hotel.guest.Guest;
import com.hotel.guest.GuestId;
import com.hotel.guest.GuestRepository;

import java.util.Objects;

/**
 * Listens to events and sends short text messages for the most urgent ones.
 */
public final class SmsNotifier implements EventListener {

    private final SmsSender sender;
    private final GuestRepository guests;

    public SmsNotifier(SmsSender sender, GuestRepository guests) {
        this.sender = Objects.requireNonNull(sender);
        this.guests = Objects.requireNonNull(guests);
    }

    @Override
    public void on(DomainEvent event) {
        if (event instanceof BookingConfirmed e) {
            text(e.guestId(), "Booking " + e.bookingId() + " confirmed: room " + e.roomNumber() + ", " + DateRange.format(e.stay().checkIn()));
        } else if (event instanceof BookingCancelled e) {
            text(e.guestId(), "Booking " + e.bookingId() + " cancelled. Refund " + e.refund());
        } else if (event instanceof WaitlistSlotOpened e) {
            text(e.guestId(), "Good news: a " + e.roomType() + " room is free for " + DateRange.format(e.stay().checkIn()));
        }
    }

    private void text(GuestId guestId, String message) {
        guests.findById(guestId).map(Guest::phone).ifPresent(phone -> sender.send(phone, message));
    }
}
