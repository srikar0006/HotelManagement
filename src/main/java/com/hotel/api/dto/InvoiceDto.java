package com.hotel.api.dto;

import com.hotel.billing.Invoice;

import java.time.Instant;
import java.util.List;

/**
 * The final invoice issued at check-out.
 */
public record InvoiceDto(String number, String bookingId, String status, List<FolioDto.Charge> lines,
                         MoneyDto total, MoneyDto amountPaid, MoneyDto balanceDue, Instant finalisedAt) {

    public static InvoiceDto from(Invoice invoice) {
        return new InvoiceDto(invoice.number(), invoice.bookingId().value(), invoice.status().name(),
                invoice.lines().stream().map(FolioDto.Charge::from).toList(), MoneyDto.from(invoice.total()),
                MoneyDto.from(invoice.amountPaid()), MoneyDto.from(invoice.balanceDue()), invoice.finalisedAt());
    }
}
