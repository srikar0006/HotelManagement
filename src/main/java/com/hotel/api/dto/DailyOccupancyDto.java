package com.hotel.api.dto;

import java.time.LocalDate;

/**
 * Occupancy of one night, for charts.
 */
public record DailyOccupancyDto(LocalDate date, int occupancyPercent) {
}
