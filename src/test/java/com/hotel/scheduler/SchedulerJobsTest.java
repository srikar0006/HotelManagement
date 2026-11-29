package com.hotel.scheduler;

import com.hotel.MutableClock;
import com.hotel.TestHotel;
import com.hotel.booking.Booking;
import com.hotel.booking.BookingRequest;
import com.hotel.booking.BookingStatus;
import com.hotel.booking.TestData;
import com.hotel.guest.Guest;
import com.hotel.infrastructure.payment.FakePaymentGateway;
import com.hotel.notification.EventOutbox;
import com.hotel.notification.NoShowMarked;
import com.hotel.room.RoomType;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests the background jobs, both one pass at a time and on a real ScheduledExecutorService. */
class SchedulerJobsTest {

    @Test
    void holdExpiryJobCancelsAbandonedBookings() {
        MutableClock clock = new MutableClock(TestData.NOW, TestData.HOTEL_ZONE);
        TestHotel hotel = new TestHotel(clock, FakePaymentGateway.reliable());
        hotel.addRoom(101, RoomType.DOUBLE);
        hotel.addGuest("G1");
        Booking abandoned = TestData.pendingBooking(hotel.rooms.findAll().get(0), TestData.stay(2, 1));
        hotel.bookings.save(abandoned);
        HoldExpiryJob job = new HoldExpiryJob(hotel.bookingService);

        assertEquals(0, job.runOnce());
        clock.advance(Duration.ofMinutes(10));
        assertEquals(1, job.runOnce());
        assertEquals(BookingStatus.CANCELLED, abandoned.status());
    }

    @Test
    void noShowJobMarksYesterdaysArrivals() {
        MutableClock clock = new MutableClock(TestData.NOW, TestData.HOTEL_ZONE);
        TestHotel hotel = new TestHotel(clock, FakePaymentGateway.reliable());
        hotel.addRoom(101, RoomType.DOUBLE);
        Guest guest = hotel.addGuest("G1");
        hotel.book(BookingRequest.builder().guest(guest.id()).stay(TestData.stay(0, 2)).roomType(RoomType.DOUBLE).build());
        NoShowJob job = new NoShowJob(hotel.bookingService);

        assertEquals(0, job.runOnce(), "still the check-in day");
        clock.advance(Duration.ofDays(1));
        assertEquals(1, job.runOnce());
        assertEquals(1, hotel.eventsOf(NoShowMarked.class).size());
    }

    /** A tiny in-memory outbox for testing the publisher job without a database. */
    private static final class ListOutbox implements EventOutbox {
        final List<StoredEvent> waiting = new ArrayList<>();
        final List<Long> published = new ArrayList<>();

        @Override
        public synchronized List<StoredEvent> fetchUnpublished(int limit) {
            return waiting.stream().filter(e -> !published.contains(e.id())).limit(limit).toList();
        }

        @Override
        public synchronized void markPublished(long id) {
            published.add(id);
        }
    }

    @Test
    void outboxJobRunsOnARealSchedulerAndPublishesEachEventOnce() throws Exception {
        ListOutbox outbox = new ListOutbox();
        outbox.waiting.add(new EventOutbox.StoredEvent(1,
                new NoShowMarked(com.hotel.booking.BookingId.of("B1"), com.hotel.guest.GuestId.of("G1"), TestData.NOW)));
        CountDownLatch delivered = new CountDownLatch(1);
        AtomicInteger deliveries = new AtomicInteger();
        OutboxPublisherJob job = new OutboxPublisherJob(outbox, event -> {
            deliveries.incrementAndGet();
            delivered.countDown();
        });

        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        try {
            job.scheduleOn(scheduler, Duration.ofMillis(20));
            assertTrue(delivered.await(5, TimeUnit.SECONDS));
            Thread.sleep(100); // let it run a few more times
        } finally {
            scheduler.shutdownNow();
        }
        assertEquals(1, deliveries.get(), "marked as published, so never sent twice");
    }

    @Test
    void aJobThatThrowsKeepsRunning() throws Exception {
        CountDownLatch threeRuns = new CountDownLatch(3);
        ScheduledJob flaky = new ScheduledJob() {
            @Override
            public int runOnce() {
                threeRuns.countDown();
                throw new IllegalStateException("database down");
            }

            @Override
            public String name() {
                return "FlakyJob";
            }
        };
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        try {
            flaky.scheduleOn(scheduler, Duration.ofMillis(10));
            assertTrue(threeRuns.await(5, TimeUnit.SECONDS), "without the catch in run() it would stop after 1");
        } finally {
            scheduler.shutdownNow();
        }
    }
}
