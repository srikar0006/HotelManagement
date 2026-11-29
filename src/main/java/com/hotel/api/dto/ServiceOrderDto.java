package com.hotel.api.dto;

import com.hotel.services.ServiceOrder;

import java.time.Instant;

/**
 * One ordered service.
 */
public record ServiceOrderDto(String id, String bookingId, String type, String description, int quantity,
                              MoneyDto total, Instant orderedAt) {

    public static ServiceOrderDto from(ServiceOrder order) {
        return new ServiceOrderDto(order.id(), order.bookingId().value(), order.type().name(), order.description(),
                order.quantity(), MoneyDto.from(order.total()), order.orderedAt());
    }
}
