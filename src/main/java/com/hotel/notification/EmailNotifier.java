package com.hotel.notification;

import com.hotel.guest.Guest;
import com.hotel.guest.GuestId;
import com.hotel.guest.GuestRepository;

import java.util.Objects;

/**
 * Listens to events and emails the guest about confirmations, cancellations, check-outs and
 * waitlist slots. Other events are ignored.
 */
public final class EmailNotifier implements EventListener {

    private final EmailSender sender;
    private final GuestRepository guests;

    public EmailNotifier(EmailSender sender, GuestRepository guests) {
        this.sender = Objects.requireNonNull(sender);
        this.guests = Objects.requireNonNull(guests);
    }

    @Override
    public void on(DomainEvent event) {
        if (event instanceof BookingConfirmed e) {
            email(e.guestId(), "Booking " + e.bookingId() + " confirmed",
                    "Your room " + e.roomNumber() + " is booked for " + e.stay() + ". Total " + e.total() + ".");
        } else if (event instanceof BookingCancelled e) {
            email(e.guestId(), "Booking " + e.bookingId() + " cancelled",
                    "Reason: " + e.reason() + ". Refund: " + e.refund() + ".");
        } else if (event instanceof CheckedOut e) {
            email(e.guestId(), "Thank you for staying with us",
                    "Your invoice for booking " + e.bookingId() + " is ready. We would love a review!");
        } else if (event instanceof WaitlistSlotOpened e) {
            email(e.guestId(), "A " + e.roomType() + " room is free",
                    "A room opened up for " + e.stay() + ". Book soon, it is first come first served.");
        }
    }

    private void email(GuestId guestId, String subject, String body) {
        guests.findById(guestId).map(Guest::email).ifPresent(email -> sender.send(email, subject, body));
    }
}
