package com.hotel.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests Result: a success always has a value, a failure always has a reason. */
class ResultTest {

    @Test
    void successWithoutValueIsRejected() {
        assertThrows(DomainException.class, () -> Result.success(null));
    }

    @Test
    void failureWithoutReasonIsRejected() {
        assertThrows(DomainException.class, () -> Result.failure(" "));
    }

    @Test
    void successGivesValue() {
        Result<String> result = Result.success("room 101");
        assertTrue(result.isSuccess());
        assertEquals("room 101", result.orElseThrow());
    }

    @Test
    void failureThrowsItsReason() {
        Result<String> result = Result.failure("no rooms left");
        assertFalse(result.isSuccess());
        DomainException e = assertThrows(DomainException.class, result::orElseThrow);
        assertEquals("no rooms left", e.getMessage());
    }
}
