package com.hotel.scheduler;

import com.hotel.notification.EventOutbox;
import com.hotel.notification.EventPublisher;

import java.util.List;
import java.util.Objects;

/**
 * Reads events waiting in the outbox, publishes them to the EventBus, and marks them published.
 * Delivery is "at least once": if the program stops between publish and mark, the event is sent
 * again next time - so listeners should cope with seeing an event twice.
 */
public final class OutboxPublisherJob extends ScheduledJob {

    private static final int BATCH_SIZE = 50;

    private final EventOutbox outbox;
    private final EventPublisher publisher;

    public OutboxPublisherJob(EventOutbox outbox, EventPublisher publisher) {
        this.outbox = Objects.requireNonNull(outbox);
        this.publisher = Objects.requireNonNull(publisher);
    }

    @Override
    public int runOnce() {
        List<EventOutbox.StoredEvent> waiting = outbox.fetchUnpublished(BATCH_SIZE);
        for (EventOutbox.StoredEvent stored : waiting) {
            publisher.publish(stored.event());
            outbox.markPublished(stored.id());
        }
        return waiting.size();
    }

    @Override
    public String name() {
        return "OutboxPublisherJob";
    }
}
