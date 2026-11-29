package com.hotel.reporting;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;

/**
 * How full the hotel was over a period: room-nights sold out of room-nights available.
 */
public record OccupancyReport(DateRange period, int roomNightsAvailable, int roomNightsSold) {

    public OccupancyReport {
        if (period == null) {
            throw new DomainException("An occupancy report needs a period");
        }
        // Invariant: 0 <= sold <= available
        if (roomNightsAvailable < 0 || roomNightsSold < 0 || roomNightsSold > roomNightsAvailable) {
            throw new DomainException("Sold room-nights (" + roomNightsSold + ") must be between 0 and available ("
                    + roomNightsAvailable + ")");
        }
    }

    /** Whole percent, rounded half up, e.g. 7 of 12 -> 58%. */
    public int occupancyPercent() {
        if (roomNightsAvailable == 0) {
            return 0;
        }
        return (roomNightsSold * 100 + roomNightsAvailable / 2) / roomNightsAvailable;
    }

    @Override
    public String toString() {
        return "Occupancy " + period + ": " + roomNightsSold + "/" + roomNightsAvailable
                + " room-nights = " + occupancyPercent() + "%";
    }
}
