package com.hotel.billing;

import com.hotel.common.DomainException;

import java.util.UUID;

/**
 * A unique key sent with a payment request. Sending the same key twice must never charge twice:
 * the gateway recognises the key and returns the first result again.
 */
public record IdempotencyKey(String value) {

    public static final int MAX_LENGTH = 100;

    public IdempotencyKey {
        // Invariant: a key is never blank and at most 100 characters
        if (value == null || value.isBlank()) {
            throw new DomainException("Idempotency key cannot be blank");
        }
        if (value.length() > MAX_LENGTH) {
            throw new DomainException("Idempotency key is longer than " + MAX_LENGTH + " characters");
        }
    }

    public static IdempotencyKey of(String value) {
        return new IdempotencyKey(value);
    }

    public static IdempotencyKey random() {
        return new IdempotencyKey(UUID.randomUUID().toString());
    }

    /** A related key for one step of a bigger operation, e.g. key "K1" -> "K1/deposit". */
    public IdempotencyKey derive(String step) {
        return new IdempotencyKey(value + "/" + step);
    }

    @Override
    public String toString() {
        return value;
    }
}
