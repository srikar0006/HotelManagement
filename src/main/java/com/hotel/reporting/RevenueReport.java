package com.hotel.reporting;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.common.Money;
import com.hotel.room.RoomType;

import java.util.EnumMap;
import java.util.Map;

/**
 * Room revenue (before tax) over a period, per room type, with the two standard hotel KPIs:
 * ADR (average daily rate = revenue / room-nights SOLD) and
 * RevPAR (revenue per available room = revenue / room-nights AVAILABLE).
 */
public record RevenueReport(DateRange period, Map<RoomType, Money> revenueByType,
                            int roomNightsSold, int roomNightsAvailable) {

    public RevenueReport {
        if (period == null || revenueByType == null) {
            throw new DomainException("A revenue report needs a period and revenue figures");
        }
        // Every room type appears, with ZERO if it earned nothing.
        Map<RoomType, Money> complete = new EnumMap<>(RoomType.class);
        for (RoomType type : RoomType.values()) {
            complete.put(type, revenueByType.getOrDefault(type, Money.ZERO));
        }
        revenueByType = Map.copyOf(complete);
    }

    public Money totalRevenue() {
        return revenueByType.values().stream().reduce(Money.ZERO, Money::plus);
    }

    /** Average Daily Rate: what a sold room-night earned on average. */
    public Money adr() {
        return roomNightsSold == 0 ? Money.ZERO : totalRevenue().divide(roomNightsSold);
    }

    /** Revenue Per Available Room-night: ADR x occupancy, the key number for hotel managers. */
    public Money revPar() {
        return roomNightsAvailable == 0 ? Money.ZERO : totalRevenue().divide(roomNightsAvailable);
    }

    @Override
    public String toString() {
        StringBuilder text = new StringBuilder("Revenue " + period);
        for (RoomType type : RoomType.values()) {
            text.append(System.lineSeparator()).append("  ").append(type).append(": ").append(revenueByType.get(type));
        }
        text.append(System.lineSeparator()).append("  Total: ").append(totalRevenue())
                .append(", ADR: ").append(adr()).append(", RevPAR: ").append(revPar());
        return text.toString();
    }
}
