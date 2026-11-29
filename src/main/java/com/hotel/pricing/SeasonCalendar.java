package com.hotel.pricing;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;
import com.hotel.common.Money;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * The hotel's calendar of peak seasons and festival dates (with each festival's fixed premium).
 */
public final class SeasonCalendar {

    private final List<DateRange> peakSeasons;
    private final Map<LocalDate, Money> festivalPremiums;

    public SeasonCalendar(List<DateRange> peakSeasons, Map<LocalDate, Money> festivalPremiums) {
        this.peakSeasons = List.copyOf(peakSeasons);
        this.festivalPremiums = Map.copyOf(festivalPremiums);
        // Invariant: peak seasons never overlap each other
        for (int i = 0; i < this.peakSeasons.size(); i++) {
            for (int j = i + 1; j < this.peakSeasons.size(); j++) {
                if (this.peakSeasons.get(i).overlaps(this.peakSeasons.get(j))) {
                    throw new DomainException("Peak seasons overlap: " + this.peakSeasons.get(i)
                            + " and " + this.peakSeasons.get(j));
                }
            }
        }
    }

    /** A calendar with no seasons and no festivals. */
    public static SeasonCalendar empty() {
        return new SeasonCalendar(List.of(), Map.of());
    }

    public boolean isPeak(LocalDate night) {
        return peakSeasons.stream().anyMatch(season -> season.containsNight(night));
    }

    /** The fixed festival premium for that night, or ZERO if it is not a festival. */
    public Money festivalPremium(LocalDate night) {
        return festivalPremiums.getOrDefault(night, Money.ZERO);
    }

    public List<DateRange> peakSeasons() {
        return peakSeasons;
    }

    public Map<LocalDate, Money> festivalPremiums() {
        return festivalPremiums;
    }
}
