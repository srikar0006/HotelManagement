package com.hotel.staff;

import com.hotel.common.DomainException;

import java.util.Objects;

/**
 * A hotel employee. What they may do depends on their Role, and only while they are active.
 */
public final class Staff {

    private final StaffId id;
    private final String name;
    private final Role role;
    private boolean active = true;

    public Staff(StaffId id, String name, Role role) {
        this.id = Objects.requireNonNull(id, "id");
        this.role = Objects.requireNonNull(role, "role");
        // Invariant: a staff member always has a name
        if (name == null || name.isBlank()) {
            throw new DomainException("Staff name cannot be blank");
        }
        this.name = name.trim();
    }

    /** Former employees keep their record (for the audit log) but can no longer do anything. */
    public void deactivate() {
        if (!active) {
            throw new DomainException("Staff " + id + " is already inactive");
        }
        active = false;
    }

    public boolean can(Role.Permission permission) {
        return active && role.permits(permission);
    }

    public StaffId id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Role role() {
        return role;
    }

    public boolean isActive() {
        return active;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Staff other)) return false;
        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return name + " (" + role + ")";
    }
}
