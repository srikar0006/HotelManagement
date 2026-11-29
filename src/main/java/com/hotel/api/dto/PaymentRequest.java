package com.hotel.api.dto;

import com.hotel.billing.PaymentMethod;
import com.hotel.billing.PaymentSplit;
import com.hotel.common.Money;

import java.util.List;

/**
 * Body of POST /api/bookings/{id}/payments: one or more parts, e.g. UPI 300000 paise + CARD 200000 paise.
 */
public record PaymentRequest(List<Part> parts) {

    /** One method and its amount in paise. */
    public record Part(PaymentMethod method, long paise) {
    }

    public PaymentSplit toSplit() {
        if (parts == null || parts.isEmpty()) {
            throw new IllegalArgumentException("At least one payment part is required");
        }
        List<PaymentSplit.Part> domainParts = parts.stream()
                .map(part -> new PaymentSplit.Part(Fields.require(part.method(), "method"), Money.ofPaise(part.paise())))
                .toList();
        Money total = domainParts.stream().map(PaymentSplit.Part::amount).reduce(Money.ZERO, Money::plus);
        return new PaymentSplit(total, domainParts);
    }
}
