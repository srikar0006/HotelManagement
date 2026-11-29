package com.hotel.infrastructure.jdbc;

import com.hotel.booking.BookingId;
import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.guest.GuestId;
import com.hotel.notification.BookingCancelled;
import com.hotel.notification.BookingConfirmed;
import com.hotel.notification.CheckedOut;
import com.hotel.notification.DomainEvent;
import com.hotel.notification.NoShowMarked;
import com.hotel.notification.RoomReleased;
import com.hotel.notification.WaitlistSlotOpened;
import com.hotel.room.RoomId;
import com.hotel.room.RoomNumber;
import com.hotel.room.RoomType;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Properties;

/**
 * Turns events into text for the outbox table and back again. Uses java.util.Properties
 * (key=value lines) because it handles escaping for us and needs no extra library.
 */
final class EventSerializer {

    private EventSerializer() {
    }

    static String toText(DomainEvent event) {
        Properties p = new Properties();
        p.setProperty("occurredAt", event.occurredAt().toString());
        if (event instanceof BookingConfirmed e) {
            p.setProperty("bookingId", e.bookingId().value());
            p.setProperty("guestId", e.guestId().value());
            p.setProperty("roomNumber", e.roomNumber().toString());
            putStay(p, e.stay());
            p.setProperty("totalPaise", Long.toString(e.total().paise()));
        } else if (event instanceof BookingCancelled e) {
            p.setProperty("bookingId", e.bookingId().value());
            p.setProperty("guestId", e.guestId().value());
            p.setProperty("reason", e.reason());
            p.setProperty("refundPaise", Long.toString(e.refund().paise()));
        } else if (event instanceof CheckedOut e) {
            p.setProperty("bookingId", e.bookingId().value());
            p.setProperty("guestId", e.guestId().value());
            p.setProperty("roomId", e.roomId().value());
        } else if (event instanceof NoShowMarked e) {
            p.setProperty("bookingId", e.bookingId().value());
            p.setProperty("guestId", e.guestId().value());
        } else if (event instanceof RoomReleased e) {
            p.setProperty("roomId", e.roomId().value());
            p.setProperty("roomType", e.roomType().name());
            putStay(p, e.stay());
        } else if (event instanceof WaitlistSlotOpened e) {
            p.setProperty("guestId", e.guestId().value());
            p.setProperty("roomType", e.roomType().name());
            putStay(p, e.stay());
        }
        StringWriter out = new StringWriter();
        try {
            p.store(out, null);
        } catch (IOException e) {
            throw new DomainException("Could not serialize " + event.type());
        }
        return out.toString();
    }

    static DomainEvent fromText(String type, String text) {
        Properties p = new Properties();
        try {
            p.load(new StringReader(text));
        } catch (IOException e) {
            throw new DomainException("Could not read outbox event " + type);
        }
        Instant at = Instant.parse(p.getProperty("occurredAt"));
        return switch (type) {
            case "BookingConfirmed" -> new BookingConfirmed(bookingId(p), guestId(p),
                    RoomNumber.parse(p.getProperty("roomNumber")), stay(p), money(p, "totalPaise"), at);
            case "BookingCancelled" -> new BookingCancelled(bookingId(p), guestId(p), p.getProperty("reason"),
                    money(p, "refundPaise"), at);
            case "CheckedOut" -> new CheckedOut(bookingId(p), guestId(p), RoomId.of(p.getProperty("roomId")), at);
            case "NoShowMarked" -> new NoShowMarked(bookingId(p), guestId(p), at);
            case "RoomReleased" -> new RoomReleased(RoomId.of(p.getProperty("roomId")),
                    RoomType.valueOf(p.getProperty("roomType")), stay(p), at);
            case "WaitlistSlotOpened" -> new WaitlistSlotOpened(guestId(p),
                    RoomType.valueOf(p.getProperty("roomType")), stay(p), at);
            default -> throw new DomainException("Unknown event type in outbox: " + type);
        };
    }

    private static void putStay(Properties p, DateRange stay) {
        p.setProperty("checkIn", stay.checkIn().toString());
        p.setProperty("checkOut", stay.checkOut().toString());
    }

    private static DateRange stay(Properties p) {
        return DateRange.of(LocalDate.parse(p.getProperty("checkIn")), LocalDate.parse(p.getProperty("checkOut")));
    }

    private static BookingId bookingId(Properties p) {
        return BookingId.of(p.getProperty("bookingId"));
    }

    private static GuestId guestId(Properties p) {
        return GuestId.of(p.getProperty("guestId"));
    }

    private static Money money(Properties p, String key) {
        return Money.ofPaise(Long.parseLong(p.getProperty(key)));
    }
}
