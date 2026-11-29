package com.hotel.audit;

import com.hotel.common.DomainException;

import java.time.Instant;

/**
 * One line in the audit log: who did what, and when.
 */
public record AuditEntry(Instant at, String actor, String action, String details) {

    public AuditEntry {
        // Invariant: every audit entry has a time, an actor and an action
        if (at == null) {
            throw new DomainException("An audit entry needs a time");
        }
        if (actor == null || actor.isBlank() || action == null || action.isBlank()) {
            throw new DomainException("An audit entry needs an actor and an action");
        }
        details = details == null ? "" : details;
    }

    @Override
    public String toString() {
        return at + "  " + actor + "  " + action + (details.isEmpty() ? "" : "  " + details);
    }
}
