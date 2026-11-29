package com.hotel.review;

import com.hotel.booking.Booking;
import com.hotel.booking.BookingId;
import com.hotel.booking.BookingRepository;
import com.hotel.booking.BookingStatus;
import com.hotel.common.DomainException;
import com.hotel.common.NotFoundException;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;

/**
 * Collects reviews: one per booking, and only after the guest checked out.
 */
public final class ReviewService {

    private final BookingRepository bookings;
    private final Clock clock;
    private final Map<BookingId, Review> reviews = new LinkedHashMap<>();

    public ReviewService(BookingRepository bookings, Clock clock) {
        this.bookings = Objects.requireNonNull(bookings);
        this.clock = Objects.requireNonNull(clock);
    }

    public synchronized Review submit(BookingId bookingId, Rating rating, String comment) {
        Booking booking = bookings.findById(bookingId)
                .orElseThrow(() -> new NotFoundException("No booking with id " + bookingId));
        // Invariant: only stays that are over (CHECKED_OUT) can be reviewed
        if (booking.status() != BookingStatus.CHECKED_OUT) {
            throw new DomainException("Only checked-out stays can be reviewed; booking " + bookingId
                    + " is " + booking.status());
        }
        // Invariant: one review per booking
        if (reviews.containsKey(bookingId)) {
            throw new DomainException("Booking " + bookingId + " has already been reviewed");
        }
        Review review = new Review(bookingId, booking.guestId(), rating, comment, clock.instant());
        reviews.put(bookingId, review);
        return review;
    }

    public synchronized List<Review> all() {
        return List.copyOf(reviews.values());
    }

    /** Average stars, e.g. 4.5 (a statistic for display, not money, so a double is fine). */
    public synchronized OptionalDouble averageStars() {
        return reviews.values().stream().mapToInt(review -> review.rating().stars()).average();
    }
}
