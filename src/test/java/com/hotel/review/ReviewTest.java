package com.hotel.review;

import com.hotel.TestHotel;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.TestData;
import com.hotel.common.DomainException;
import com.hotel.guest.Guest;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests reviews: rating 1-5, only after check-out, one per booking. */
class ReviewTest {

    private TestHotel hotel;
    private Booking booking;

    @BeforeEach
    void setUp() {
        hotel = new TestHotel();
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        booking = hotel.book(BookingRequest.builder().guest(guest.id()).stay(TestData.stay(0, 1))
                .roomType(RoomType.DOUBLE).build());
    }

    private void finishStay() {
        hotel.bookingService.checkIn(booking.id());
        hotel.payBalance(booking);
        hotel.bookingService.checkOut(booking.id());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6, -1})
    void ratingOutside1To5IsRejected(int stars) {
        assertThrows(DomainException.class, () -> Rating.of(stars));
    }

    @Test
    void cannotReviewBeforeCheckOut() {
        assertThrows(DomainException.class, () -> hotel.reviews.submit(booking.id(), Rating.of(5), "Great"));
        hotel.bookingService.checkIn(booking.id());
        assertThrows(DomainException.class, () -> hotel.reviews.submit(booking.id(), Rating.of(5), "Great"));
    }

    @Test
    void oneReviewPerBooking() {
        finishStay();
        hotel.reviews.submit(booking.id(), Rating.of(4), "Nice and clean");
        assertThrows(DomainException.class, () -> hotel.reviews.submit(booking.id(), Rating.of(1), "Changed my mind"));
        assertEquals(1, hotel.reviews.all().size());
        assertEquals(4.0, hotel.reviews.averageStars().orElseThrow());
    }

    @Test
    void overlongCommentIsRejected() {
        finishStay();
        String essay = "a".repeat(Review.MAX_COMMENT_LENGTH + 1);
        assertThrows(DomainException.class, () -> hotel.reviews.submit(booking.id(), Rating.of(3), essay));
    }
}
