package com.hotel.api.dto;

import com.hotel.common.Money;

/**
 * Money in JSON: exact paise for calculations plus a ready-to-show string, e.g. {"paise":123450,"formatted":"₹1,234.50"}.
 */
public record MoneyDto(long paise, String formatted) {

    public static MoneyDto from(Money money) {
        return new MoneyDto(money.paise(), money.toString());
    }
}
