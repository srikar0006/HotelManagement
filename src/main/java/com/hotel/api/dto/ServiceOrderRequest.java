package com.hotel.api.dto;

import com.hotel.services.ServiceType;

/**
 * Body of POST /api/bookings/{id}/services.
 */
public record ServiceOrderRequest(ServiceType type, Integer quantity) {

    public ServiceType requiredType() {
        return Fields.require(type, "type");
    }

    public int quantityOrOne() {
        return quantity == null ? 1 : quantity;
    }
}
