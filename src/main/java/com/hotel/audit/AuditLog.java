package com.hotel.audit;

import com.hotel.notification.DomainEvent;
import com.hotel.notification.EventListener;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * An append-only record of staff actions and domain events. Entries can be added but never
 * changed or removed. Also listens to every domain event as the actor "system".
 */
public final class AuditLog implements EventListener {

    private final Clock clock;
    private final List<AuditEntry> entries = new ArrayList<>();

    public AuditLog(Clock clock) {
        this.clock = Objects.requireNonNull(clock);
    }

    public synchronized void record(String actor, String action, String details) {
        entries.add(new AuditEntry(clock.instant(), actor, action, details));
    }

    @Override
    public void on(DomainEvent event) {
        record("system", event.type(), event.toString());
    }

    /** A copy, so nobody can change the log from outside. */
    public synchronized List<AuditEntry> entries() {
        return List.copyOf(entries);
    }

    public synchronized List<AuditEntry> entriesBy(String actor) {
        return entries.stream().filter(entry -> entry.actor().equals(actor)).toList();
    }
}
