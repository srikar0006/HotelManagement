package com.hotel.billing;

import com.hotel.common.DomainException;
import com.hotel.common.Money;

import java.util.ArrayList;
import java.util.List;

/**
 * One payment split over several methods, e.g. ₹3,000 by UPI + ₹2,000 by card.
 * The parts always add up EXACTLY to the total.
 */
public record PaymentSplit(Money total, List<Part> parts) {

    /** One method and how much it pays. */
    public record Part(PaymentMethod method, Money amount) {
        public Part {
            if (method == null || amount == null) {
                throw new DomainException("A payment part needs a method and amount");
            }
            // Invariant: each part pays something
            if (amount.isZero()) {
                throw new DomainException("A payment part must be more than ₹0");
            }
        }
    }

    public PaymentSplit {
        if (total == null || parts == null || parts.isEmpty()) {
            throw new DomainException("A payment split needs a total and at least one part");
        }
        parts = List.copyOf(parts);
        // Invariant: the parts add up exactly to the total
        Money sum = parts.stream().map(Part::amount).reduce(Money.ZERO, Money::plus);
        if (!sum.equals(total)) {
            throw new DomainException("Payment parts add up to " + sum + " but the total is " + total);
        }
    }

    /** The whole amount with one method. */
    public static PaymentSplit single(PaymentMethod method, Money amount) {
        return new PaymentSplit(amount, List.of(new Part(method, amount)));
    }

    /** Shares the total equally between the methods (extra paise go to the first ones). */
    public static PaymentSplit evenly(Money total, List<PaymentMethod> methods) {
        List<Money> shares = total.allocate(methods.size());
        List<Part> parts = new ArrayList<>();
        for (int i = 0; i < methods.size(); i++) {
            parts.add(new Part(methods.get(i), shares.get(i)));
        }
        return new PaymentSplit(total, parts);
    }
}
