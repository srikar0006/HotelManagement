package com.hotel.pricing;

import com.hotel.common.Money;
import com.hotel.room.RoomType;

import java.time.LocalDate;

/**
 * Prices ONE room of a given type for ONE night. Surcharges are Decorators that wrap another
 * PricingPolicy and add to its price, so rules can be combined like building blocks.
 */
public interface PricingPolicy {

    Money nightlyRate(RoomType type, LocalDate night);
}
