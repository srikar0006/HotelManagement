package com.hotel.notification;

/**
 * Something that reacts to domain events (Observer pattern), e.g. the email notifier.
 */
@FunctionalInterface
public interface EventListener {

    void on(DomainEvent event);
}
