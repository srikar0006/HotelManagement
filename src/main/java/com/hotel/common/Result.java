package com.hotel.common;

/**
 * The outcome of an operation that can fail in an expected way: either a value or an error message.
 * Used where failure is normal (e.g. "no room available"), so callers are forced to handle it.
 */
public sealed interface Result<T> permits Result.Success, Result.Failure {

    /** The operation worked and produced a value. */
    record Success<T>(T value) implements Result<T> {
        public Success {
            // Invariant: a success always carries a value
            if (value == null) {
                throw new DomainException("A successful result must have a value");
            }
        }
    }

    /** The operation failed for the given reason. */
    record Failure<T>(String error) implements Result<T> {
        public Failure {
            // Invariant: a failure always explains why
            if (error == null || error.isBlank()) {
                throw new DomainException("A failed result must have an error message");
            }
        }
    }

    static <T> Result<T> success(T value) {
        return new Success<>(value);
    }

    static <T> Result<T> failure(String error) {
        return new Failure<>(error);
    }

    default boolean isSuccess() {
        return this instanceof Success;
    }

    /** Returns the value, or throws DomainException with the error message if this is a failure. */
    default T orElseThrow() {
        if (this instanceof Success<T> success) {
            return success.value();
        }
        throw new DomainException(((Failure<T>) this).error());
    }
}
