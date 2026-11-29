package com.hotel.guest;

import com.hotel.common.DomainException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests Email: valid format only, normalised to lower case. */
class EmailTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "plainaddress", "@no-name.com", "name@", "name@domain",
            "two@@signs.com", "spa ce@x.com", "name@domain.c"})
    void invalidEmailsAreRejected(String text) {
        assertThrows(DomainException.class, () -> Email.of(text));
    }

    @Test
    void nullIsRejected() {
        assertThrows(DomainException.class, () -> Email.of(null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"asha@example.com", "ravi.kumar+hotel@mail.co.in", "a_b-c@x-y.org"})
    void validEmailsAreAccepted(String text) {
        assertEquals(text, Email.of(text).value());
    }

    @Test
    void isTrimmedAndLowerCased() {
        assertEquals(Email.of("asha@example.com"), Email.of("  Asha@Example.COM "));
    }
}
