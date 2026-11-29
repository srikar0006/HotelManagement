package com.hotel.staff;

import java.util.EnumSet;
import java.util.Set;

/**
 * A staff member's job, which decides what they are allowed to do.
 */
public enum Role {

    RECEPTIONIST(EnumSet.of(Permission.VIEW_BOOKINGS, Permission.QUOTE, Permission.BOOK, Permission.MODIFY,
            Permission.CANCEL, Permission.CHECK_IN_OUT, Permission.TAKE_PAYMENT, Permission.ADD_SERVICE,
            Permission.MANAGE_GUESTS)),
    HOUSEKEEPER(EnumSet.of(Permission.HOUSEKEEPING)),
    MANAGER(EnumSet.allOf(Permission.class));

    /** Single actions that can be allowed or forbidden. */
    public enum Permission {
        VIEW_BOOKINGS, QUOTE, BOOK, MODIFY, CANCEL, CHECK_IN_OUT, MARK_NO_SHOW,
        TAKE_PAYMENT, ADD_SERVICE, MANAGE_GUESTS, HOUSEKEEPING, VIEW_REPORTS
    }

    private final Set<Permission> permissions;

    Role(Set<Permission> permissions) {
        this.permissions = permissions;
    }

    public boolean permits(Permission permission) {
        return permissions.contains(permission);
    }

    public Set<Permission> permissions() {
        return Set.copyOf(permissions);
    }
}
