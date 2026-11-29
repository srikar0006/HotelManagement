package com.hotel.notification;

import java.util.List;

/**
 * Port to the transactional outbox: events saved together with the data they describe, waiting
 * to be published. The JDBC OutboxRepository implements it; OutboxPublisherJob reads it.
 */
public interface EventOutbox {

    /** An event waiting in the outbox, with its row id. */
    record StoredEvent(long id, DomainEvent event) {
    }

    /** The oldest events not published yet, at most "limit" of them. */
    List<StoredEvent> fetchUnpublished(int limit);

    void markPublished(long id);
}
