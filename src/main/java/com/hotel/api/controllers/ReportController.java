package com.hotel.api.controllers;

import com.hotel.api.StaffGuard;
import com.hotel.api.auth.AuthInterceptor;
import com.hotel.api.dto.DailyOccupancyDto;
import com.hotel.api.dto.OccupancyReportDto;
import com.hotel.api.dto.RevenueReportDto;
import com.hotel.common.DateRange;
import com.hotel.reporting.ReportService;
import com.hotel.staff.Role;
import com.hotel.staff.Staff;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Manager reports for a period [from, to): occupancy, revenue (ADR, RevPAR) and nightly occupancy.
 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reports;
    private final StaffGuard guard;

    public ReportController(ReportService reports, StaffGuard guard) {
        this.reports = reports;
        this.guard = guard;
    }

    @GetMapping("/occupancy")
    public OccupancyReportDto occupancy(@RequestAttribute(AuthInterceptor.STAFF) Staff staff,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        guard.require(staff, Role.Permission.VIEW_REPORTS, "view occupancy report");
        return OccupancyReportDto.from(reports.occupancy(DateRange.of(from, to)));
    }

    @GetMapping("/revenue")
    public RevenueReportDto revenue(@RequestAttribute(AuthInterceptor.STAFF) Staff staff,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        guard.require(staff, Role.Permission.VIEW_REPORTS, "view revenue report");
        return RevenueReportDto.from(reports.revenue(DateRange.of(from, to)));
    }

    @GetMapping("/daily-occupancy")
    public List<DailyOccupancyDto> daily(@RequestAttribute(AuthInterceptor.STAFF) Staff staff,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        guard.require(staff, Role.Permission.VIEW_REPORTS, "view daily occupancy");
        return reports.dailyOccupancy(DateRange.of(from, to)).entrySet().stream()
                .map(entry -> new DailyOccupancyDto(entry.getKey(), entry.getValue()))
                .toList();
    }
}
