package com.hotel.api.dto;

import com.hotel.guest.Guest;

import java.time.LocalDate;

/**
 * A guest. The ID-proof number is masked (only the last 4 characters are shown).
 */
public record GuestDto(String id, String name, String email, String phone, LocalDate dateOfBirth, String idProof,
                       String tier, boolean blacklisted, String blacklistReason) {

    public static GuestDto from(Guest guest) {
        return new GuestDto(guest.id().value(), guest.name(), guest.email().value(), guest.phone().value(),
                guest.dateOfBirth(), guest.idProof().toString(), guest.tier().name(), guest.isBlacklisted(),
                guest.blacklistReason());
    }
}
