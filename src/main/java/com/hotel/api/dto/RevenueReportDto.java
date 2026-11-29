package com.hotel.api.dto;

import com.hotel.reporting.RevenueReport;
import com.hotel.room.RoomType;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Revenue per room type with ADR and RevPAR.
 */
public record RevenueReportDto(LocalDate from, LocalDate to, Map<String, MoneyDto> revenueByType, MoneyDto total,
                               MoneyDto adr, MoneyDto revPar, int roomNightsSold, int roomNightsAvailable) {

    public static RevenueReportDto from(RevenueReport report) {
        Map<String, MoneyDto> byType = new LinkedHashMap<>();
        for (RoomType type : RoomType.values()) {
            byType.put(type.name(), MoneyDto.from(report.revenueByType().get(type)));
        }
        return new RevenueReportDto(report.period().checkIn(), report.period().checkOut(), byType,
                MoneyDto.from(report.totalRevenue()), MoneyDto.from(report.adr()), MoneyDto.from(report.revPar()),
                report.roomNightsSold(), report.roomNightsAvailable());
    }
}
