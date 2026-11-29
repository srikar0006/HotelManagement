package com.hotel.guest;

import com.hotel.common.DomainException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Tests IdProof: number must match its type's format, and is masked when printed. */
class IdProofTest {

    @Test
    void wrongFormatsAreRejected() {
        assertThrows(DomainException.class, () -> IdProof.of(IdProof.Type.AADHAAR, "12345"));
        assertThrows(DomainException.class, () -> IdProof.of(IdProof.Type.PASSPORT, "12345678"));
        assertThrows(DomainException.class, () -> IdProof.of(IdProof.Type.VOTER_ID, "AB1234567"));
        assertThrows(DomainException.class, () -> IdProof.of(null, "123456789012"));
    }

    @Test
    void validNumbersAreAccepted() {
        assertEquals("123456789012", IdProof.of(IdProof.Type.AADHAAR, "1234 5678 9012").number());
        assertEquals("K1234567", IdProof.of(IdProof.Type.PASSPORT, "k1234567").number());
        assertEquals("MH0120190001234", IdProof.of(IdProof.Type.DRIVING_LICENCE, "MH01-2019-0001234").number());
    }

    @Test
    void toStringHidesNumber() {
        String printed = IdProof.of(IdProof.Type.AADHAAR, "123456789012").toString();
        assertEquals("AADHAAR ********9012", printed);
        assertFalse(printed.contains("12345678"));
    }
}
