package com.hotel.notification;

/**
 * Port for sending a domain event to whoever is interested. EventBus is the in-process version.
 */
@FunctionalInterface
public interface EventPublisher {

    void publish(DomainEvent event);
}
