package com.hotel.room;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;

/**
 * A planned period when a room cannot be booked, e.g. "repainting, 3rd to 5th".
 */
public record MaintenanceBlock(DateRange period, String reason) {

    public MaintenanceBlock {
        if (period == null) {
            throw new DomainException("A maintenance block needs a period");
        }
        // Invariant: every maintenance block says why the room is blocked
        if (reason == null || reason.isBlank()) {
            throw new DomainException("A maintenance block needs a reason");
        }
    }

    /** True if this block shares at least one night with the given stay. */
    public boolean overlaps(DateRange stay) {
        return period.overlaps(stay);
    }
}
