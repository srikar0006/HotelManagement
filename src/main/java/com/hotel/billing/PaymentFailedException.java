package com.hotel.billing;

import com.hotel.common.DomainException;

/**
 * Thrown when a payment did not go through (declined, or no answer even after retries).
 */
public class PaymentFailedException extends DomainException {

    private static final long serialVersionUID = 1L;

    public PaymentFailedException(String message) {
        super(message);
    }
}
