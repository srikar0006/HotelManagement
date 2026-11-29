package com.hotel.guest;

import com.hotel.common.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests PhoneNumber: Indian mobiles only, normalised to +91XXXXXXXXXX. */
class PhoneNumberTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "12345", "5876543210", "98765432101", "+1 9876543210", "98765abcde"})
    void invalidNumbersAreRejected(String text) {
        assertThrows(DomainException.class, () -> PhoneNumber.of(text));
    }

    @Test
    void nullIsRejected() {
        assertThrows(DomainException.class, () -> PhoneNumber.of(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"9876543210", "+91 98765 43210", "09876543210", "919876543210", "091-9876543210"})
    void commonFormatsAreNormalised(String text) {
        assertEquals("+919876543210", PhoneNumber.of(text).value());
    }
}
