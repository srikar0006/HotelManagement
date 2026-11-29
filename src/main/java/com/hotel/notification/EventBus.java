package com.hotel.notification;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * In-process Observer: delivers each event to every subscribed listener, in subscription order.
 * A failing listener (e.g. email server down) is recorded but never stops the others or the caller.
 */
public final class EventBus implements EventPublisher {

    private final List<EventListener> listeners = new CopyOnWriteArrayList<>();
    private final List<String> failures = new CopyOnWriteArrayList<>();

    public void subscribe(EventListener listener) {
        listeners.add(Objects.requireNonNull(listener));
    }

    @Override
    public void publish(DomainEvent event) {
        for (EventListener listener : listeners) {
            try {
                listener.on(event);
            } catch (RuntimeException e) {
                String message = listener.getClass().getSimpleName() + " failed on " + event.type() + ": " + e.getMessage();
                failures.add(message);
                System.err.println("[EventBus] " + message);
            }
        }
    }

    /** Messages of listeners that threw, for monitoring and tests. */
    public List<String> failures() {
        return new ArrayList<>(failures);
    }
}
