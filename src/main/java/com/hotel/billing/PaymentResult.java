package com.hotel.billing;

import com.hotel.common.DomainException;
import com.hotel.common.Money;

/**
 * What a payment gateway answered. Sealed, so code that handles a result must handle all three:
 * Success (money moved), Declined (definitely no money moved), Unknown (we do not know - e.g. timeout).
 */
public sealed interface PaymentResult permits PaymentResult.Success, PaymentResult.Declined, PaymentResult.Unknown {

    /** The money was taken (or refunded). */
    record Success(String transactionId, Money amount) implements PaymentResult {
        public Success {
            // Invariant: a successful payment always has a transaction id and an amount
            if (transactionId == null || transactionId.isBlank() || amount == null) {
                throw new DomainException("A successful payment needs a transaction id and amount");
            }
        }
    }

    /** The bank or gateway said no. Safe to tell the guest; no money moved. */
    record Declined(String reason) implements PaymentResult {
        public Declined {
            if (reason == null || reason.isBlank()) {
                throw new DomainException("A declined payment needs a reason");
            }
        }
    }

    /** No clear answer (timeout, network error). Money MAY have moved, so retry with the SAME key. */
    record Unknown(String reason) implements PaymentResult {
        public Unknown {
            if (reason == null || reason.isBlank()) {
                throw new DomainException("An unknown payment result needs a reason");
            }
        }
    }

    default boolean isSuccess() {
        return this instanceof Success;
    }

    /** A short explanation for logs and error messages. */
    default String describe() {
        if (this instanceof Success success) {
            return "paid " + success.amount() + " (" + success.transactionId() + ")";
        }
        if (this instanceof Declined declined) {
            return "declined: " + declined.reason();
        }
        return "unknown: " + ((Unknown) this).reason();
    }
}
