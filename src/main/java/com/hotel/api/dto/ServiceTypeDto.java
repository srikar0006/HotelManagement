package com.hotel.api.dto;

import com.hotel.services.ServiceType;

/**
 * A service guests can order, with its unit price.
 */
public record ServiceTypeDto(String name, String description, MoneyDto unitPrice) {

    public static ServiceTypeDto from(ServiceType type) {
        return new ServiceTypeDto(type.name(), type.description(), MoneyDto.from(type.unitPrice()));
    }
}
