package com.hotel.services;

import com.hotel.common.Money;

/**
 * Extra services a checked-in guest can order, each with a price per unit.
 */
public enum ServiceType {

    ROOM_SERVICE("Room service meal", Money.rupees(450)),
    BREAKFAST("Breakfast buffet", Money.rupees(600)),
    LAUNDRY("Laundry (per bag)", Money.rupees(300)),
    MINIBAR("Minibar item", Money.rupees(200)),
    SPA("Spa session", Money.rupees(2_500)),
    AIRPORT_PICKUP("Airport pickup", Money.rupees(1_200));

    private final String description;
    private final Money unitPrice;

    ServiceType(String description, Money unitPrice) {
        this.description = description;
        this.unitPrice = unitPrice;
    }

    public String description() {
        return description;
    }

    public Money unitPrice() {
        return unitPrice;
    }
}
