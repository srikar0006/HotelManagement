package com.hotel.api.dto;

import com.hotel.reporting.OccupancyReport;

import java.time.LocalDate;

/**
 * Occupancy for a period ("to" is exclusive, like a check-out date).
 */
public record OccupancyReportDto(LocalDate from, LocalDate to, int roomNightsAvailable, int roomNightsSold,
                                 int occupancyPercent) {

    public static OccupancyReportDto from(OccupancyReport report) {
        return new OccupancyReportDto(report.period().checkIn(), report.period().checkOut(),
                report.roomNightsAvailable(), report.roomNightsSold(), report.occupancyPercent());
    }
}
