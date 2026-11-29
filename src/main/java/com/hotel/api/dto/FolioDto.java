package com.hotel.api.dto;

import com.hotel.billing.ChargeLine;
import com.hotel.billing.Folio;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * A booking's running bill: charges, payments, refunds and what is still owed.
 */
public record FolioDto(String bookingId, List<Charge> charges, List<Payment> payments, List<Refund> refunds,
                       MoneyDto totalCharges, MoneyDto amountPaid, MoneyDto balanceDue, boolean closed) {

    public record Charge(LocalDate date, String description, String type, MoneyDto amount) {
        static Charge from(ChargeLine line) {
            return new Charge(line.date(), line.description(), line.type().name(), MoneyDto.from(line.amount()));
        }
    }

    public record Payment(String transactionId, String method, MoneyDto amount, Instant at) {
    }

    public record Refund(String transactionId, MoneyDto amount, Instant at) {
    }

    public static FolioDto from(Folio folio) {
        return new FolioDto(folio.bookingId().value(),
                folio.charges().stream().map(Charge::from).toList(),
                folio.payments().stream().map(p -> new Payment(p.transactionId(), p.method().name(),
                        MoneyDto.from(p.amount()), p.at())).toList(),
                folio.refunds().stream().map(r -> new Refund(r.transactionId(), MoneyDto.from(r.amount()), r.at())).toList(),
                MoneyDto.from(folio.totalCharges()), MoneyDto.from(folio.amountPaid()),
                MoneyDto.from(folio.balanceDue()), folio.isClosed());
    }
}
