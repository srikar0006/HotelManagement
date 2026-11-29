package com.hotel.billing;

import com.hotel.common.DomainException;
import com.hotel.common.Money;

import java.time.Instant;

/**
 * A separate document that reduces what a FINAL invoice charged, e.g. "₹500 off: noisy room".
 * The invoice itself never changes; the credit note is linked to it by number.
 */
public record CreditNote(String number, String invoiceNumber, Money amount, String reason, Instant issuedAt) {

    public CreditNote {
        if (number == null || invoiceNumber == null || amount == null || issuedAt == null) {
            throw new DomainException("A credit note needs a number, invoice number, amount and date");
        }
        // Invariant: a credit note is for a positive amount and says why
        if (amount.isZero()) {
            throw new DomainException("A credit note must be for more than ₹0");
        }
        if (reason == null || reason.isBlank()) {
            throw new DomainException("A credit note needs a reason");
        }
    }

    /**
     * Issues a credit note against a final invoice.
     *
     * @param alreadyCredited total of earlier credit notes for this invoice
     */
    public static CreditNote against(Invoice invoice, String number, Money amount, String reason,
                                     Money alreadyCredited, Instant now) {
        if (!invoice.isFinal()) {
            throw new DomainException("Invoice " + invoice.number() + " is still a draft: just change it");
        }
        // Invariant: all credit notes together never exceed the invoice total
        if (alreadyCredited.plus(amount).isGreaterThan(invoice.total())) {
            throw new DomainException("Credit notes would exceed the invoice total of " + invoice.total());
        }
        return new CreditNote(number, invoice.number(), amount, reason, now);
    }
}
