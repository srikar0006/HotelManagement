package com.hotel.room;

import java.util.Set;

/**
 * The physical state of a room, as a small state machine.
 * AVAILABLE <-> OCCUPIED -> DIRTY -> CLEANING -> AVAILABLE, and AVAILABLE <-> MAINTENANCE.
 */
public enum RoomStatus {

    AVAILABLE,
    OCCUPIED,
    DIRTY,
    CLEANING,
    MAINTENANCE;

    /** The states this state is allowed to move to next. */
    public Set<RoomStatus> allowedNext() {
        return switch (this) {
            case AVAILABLE -> Set.of(OCCUPIED, MAINTENANCE);
            case OCCUPIED -> Set.of(AVAILABLE, DIRTY);
            case DIRTY -> Set.of(CLEANING);
            case CLEANING -> Set.of(AVAILABLE);
            case MAINTENANCE -> Set.of(AVAILABLE);
        };
    }

    public boolean canMoveTo(RoomStatus next) {
        return allowedNext().contains(next);
    }

    /** Only an AVAILABLE room can be given to a guest; DIRTY, CLEANING and MAINTENANCE rooms cannot. */
    public boolean isAssignable() {
        return this == AVAILABLE;
    }
}
