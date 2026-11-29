package com.hotel.billing;

import com.hotel.booking.BookingId;
import com.hotel.common.DomainException;
import com.hotel.common.Money;

import java.time.Clock;
import java.util.List;
import java.util.Objects;

/**
 * Gives money back to a guest through the payment gateway, payment by payment.
 * Never refunds more than the guest actually paid.
 */
public class RefundService {

    private final BillingService billing;
    private final PaymentGateway gateway;
    private final Clock clock;

    public RefundService(BillingService billing, PaymentGateway gateway, Clock clock) {
        this.billing = Objects.requireNonNull(billing);
        this.gateway = Objects.requireNonNull(gateway);
        this.clock = Objects.requireNonNull(clock);
    }

    /**
     * Refunds the given amount, taking it from the guest's payments in order.
     * Returns the amount refunded (ZERO if amount is ZERO).
     */
    public Money refund(BookingId bookingId, Money amount, IdempotencyKey key) {
        Folio folio = billing.folio(bookingId);
        // Invariant: a refund never exceeds the amount paid
        if (amount.isGreaterThan(folio.amountPaid())) {
            throw new DomainException("Cannot refund " + amount + ": only " + folio.amountPaid() + " was paid");
        }
        Money stillToRefund = amount;
        List<Folio.Payment> payments = folio.payments();
        for (int i = 0; i < payments.size() && !stillToRefund.isZero(); i++) {
            Folio.Payment payment = payments.get(i);
            Money part = Money.min(stillToRefund, folio.refundableFor(payment));
            if (part.isZero()) {
                continue;
            }
            PaymentResult result = gateway.refund(key.derive("refund-" + i), payment.transactionId(), part);
            if (!(result instanceof PaymentResult.Success success)) {
                throw new PaymentFailedException("Refund failed (" + result.describe() + "); "
                        + amount.minus(stillToRefund) + " was refunded so far");
            }
            billing.recordRefund(bookingId,
                    new Folio.Refund(success.transactionId(), payment.transactionId(), part, clock.instant()));
            stillToRefund = stillToRefund.minus(part);
        }
        return amount;
    }
}
