package com.hotel.api.dto;

import com.hotel.booking.Booking;
import com.hotel.booking.BookingStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * A booking. allowedActions lists the status changes that are legal right now (from the domain's
 * state machine), so the frontend can enable only those buttons.
 */
public record BookingDto(String id, String guestId, int roomNumber, String roomType, LocalDate checkIn,
                         LocalDate checkOut, int nights, int adults, List<Integer> childAges, boolean extraBed,
                         String ratePlan, String status, MoneyDto roomCharge, MoneyDto tax, MoneyDto total,
                         String cancellationReason, Instant createdAt, Instant holdExpiresAt,
                         List<String> allowedActions) {

    public static BookingDto from(Booking booking) {
        return new BookingDto(booking.id().value(), booking.guestId().value(), booking.room().roomNumber().value(),
                booking.room().roomType().name(), booking.stay().checkIn(), booking.stay().checkOut(),
                booking.stay().numberOfNights(), booking.room().occupancy().adults(),
                booking.room().occupancy().childAges(), booking.room().occupancy().extraBed(),
                booking.ratePlan().name(), booking.status().name(), MoneyDto.from(booking.roomCharge()),
                MoneyDto.from(booking.tax()), MoneyDto.from(booking.total()), booking.cancellationReason(),
                booking.createdAt(), booking.hold().expiresAt(), actionsFor(booking.status()));
    }

    /** Maps the state machine's allowed next states to API action names. */
    private static List<String> actionsFor(BookingStatus status) {
        return status.allowedNext().stream()
                .map(next -> switch (next) {
                    case CHECKED_IN -> "check-in";
                    case CHECKED_OUT -> "check-out";
                    case CANCELLED -> "cancel";
                    case NO_SHOW -> "no-show";
                    case PENDING, CONFIRMED -> "";   // confirming happens by paying the deposit
                })
                .filter(action -> !action.isEmpty())
                .sorted()
                .toList();
    }
}
