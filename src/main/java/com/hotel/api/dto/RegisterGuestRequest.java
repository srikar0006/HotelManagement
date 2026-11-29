package com.hotel.api.dto;

import com.hotel.guest.Email;
import com.hotel.guest.Guest;
import com.hotel.guest.GuestId;
import com.hotel.guest.IdProof;
import com.hotel.guest.PhoneNumber;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Body of POST /api/guests. Validation happens in the domain value objects (Email, PhoneNumber, ...).
 */
public record RegisterGuestRequest(String name, String email, String phone, LocalDate dateOfBirth,
                                   IdProof.Type idProofType, String idProofNumber) {

    public Guest toGuest(Clock clock) {
        Fields.require(dateOfBirth, "dateOfBirth");
        Fields.require(idProofType, "idProofType");
        return Guest.register(GuestId.newId(), name, Email.of(email), PhoneNumber.of(phone), dateOfBirth,
                IdProof.of(idProofType, idProofNumber), clock);
    }
}
