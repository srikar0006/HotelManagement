package com.hotel.review;

import com.hotel.booking.BookingId;
import com.hotel.common.DomainException;
import com.hotel.guest.GuestId;

import java.time.Instant;

/**
 * A guest's review of one stay.
 */
public record Review(BookingId bookingId, GuestId guestId, Rating rating, String comment, Instant writtenAt) {

    public static final int MAX_COMMENT_LENGTH = 1_000;

    public Review {
        if (bookingId == null || guestId == null || rating == null || writtenAt == null) {
            throw new DomainException("A review needs a booking, guest, rating and date");
        }
        comment = comment == null ? "" : comment.trim();
        // Invariant: a comment is at most 1,000 characters
        if (comment.length() > MAX_COMMENT_LENGTH) {
            throw new DomainException("Review comment is longer than " + MAX_COMMENT_LENGTH + " characters");
        }
    }
}
