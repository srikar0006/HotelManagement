package com.hotel.booking;

import com.hotel.TestHotel;
import com.hotel.billing.IdempotencyKey;
import com.hotel.billing.PaymentMethod;
import com.hotel.common.DomainException;
import com.hotel.guest.Guest;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.RepeatedTest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 100 guests press "Book" for the hotel's LAST suite at the same moment. Exactly one may win.
 * Without the per-room lock in BookingService this fails: several threads all see the suite as
 * free before any of them has saved its booking ("check-then-act" race), and the hotel is overbooked.
 *
 * Real result against the naive (lock-free) version, 5 repetitions:
 *   expected: <1> but was: <100>, <30>, <24>, <12>, ...   -> up to 100 guests in ONE suite.
 * After adding the per-room ReentrantLock: 1, 1, 1, 1, 1.
 */
class OverbookingConcurrencyTest {

    private static final int THREADS = 100;

    @RepeatedTest(5)
    void exactlyOneOfHundredThreadsGetsTheLastSuite() throws Exception {
        TestHotel hotel = new TestHotel();
        hotel.addRoom(301, RoomType.SUITE);
        List<Guest> guests = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            guests.add(hotel.addGuest("G" + i));
        }

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch startingGun = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger soldOut = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        for (Guest guest : guests) {
            futures.add(pool.submit(() -> {
                BookingRequest request = BookingRequest.builder().guest(guest.id())
                        .stay(TestData.stay(5, 2)).roomType(RoomType.SUITE).build();
                startingGun.await(); // every thread waits here so they all start together
                try {
                    hotel.bookingService.book(request, PaymentMethod.UPI, IdempotencyKey.random());
                    successes.incrementAndGet();
                } catch (DomainException expected) {
                    soldOut.incrementAndGet();
                }
                return null;
            }));
        }
        startingGun.countDown();
        for (Future<?> future : futures) {
            future.get(30, TimeUnit.SECONDS); // re-throws any unexpected exception
        }
        pool.shutdown();
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));

        assertEquals(1, successes.get(), "exactly one guest gets the suite");
        assertEquals(THREADS - 1, soldOut.get());
        long activeSuiteBookings = hotel.bookings.findAll().stream().filter(Booking::isActive).count();
        assertEquals(1, activeSuiteBookings, "the room is never double-booked");
    }
}
