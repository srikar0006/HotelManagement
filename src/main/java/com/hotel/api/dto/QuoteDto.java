package com.hotel.api.dto;

import com.hotel.billing.Deposit;
import com.hotel.pricing.NightPrice;
import com.hotel.pricing.PriceQuote;

import java.time.LocalDate;
import java.util.List;

/**
 * A full price breakdown, night by night, plus the deposit needed to confirm.
 */
public record QuoteDto(String roomType, LocalDate checkIn, LocalDate checkOut, List<Night> nights,
                       MoneyDto baseTotal, MoneyDto surcharges, MoneyDto extraGuests, MoneyDto subtotal,
                       MoneyDto discount, String discountDescription, MoneyDto preTaxTotal, MoneyDto tax,
                       MoneyDto total, MoneyDto deposit) {

    /** One night of the stay. */
    public record Night(LocalDate date, MoneyDto baseRate, MoneyDto surcharges, MoneyDto extraGuests, MoneyDto total) {
        static Night from(NightPrice night) {
            return new Night(night.night(), MoneyDto.from(night.baseRate()), MoneyDto.from(night.surcharges()),
                    MoneyDto.from(night.extraGuestFee()), MoneyDto.from(night.total()));
        }
    }

    public static QuoteDto from(PriceQuote quote) {
        return new QuoteDto(quote.roomType().name(), quote.stay().checkIn(), quote.stay().checkOut(),
                quote.nights().stream().map(Night::from).toList(), MoneyDto.from(quote.baseTotal()),
                MoneyDto.from(quote.surchargeTotal()), MoneyDto.from(quote.extraGuestTotal()),
                MoneyDto.from(quote.subtotal()), MoneyDto.from(quote.discountTotal()), quote.discount().description(),
                MoneyDto.from(quote.preTaxTotal()), MoneyDto.from(quote.tax()), MoneyDto.from(quote.total()),
                MoneyDto.from(Deposit.requiredFor(quote.total()).amount()));
    }
}
