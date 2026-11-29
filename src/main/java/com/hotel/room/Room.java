package com.hotel.room;

import com.hotel.common.DateRange;
import com.hotel.common.DomainException;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A physical hotel room: its number, type, amenities, current status and planned maintenance.
 * Status only changes through behaviour methods that follow the RoomStatus state machine.
 */
public final class Room {

    private final RoomId id;
    private final RoomNumber number;
    private final RoomType type;
    private final Set<Amenity> amenities;
    private RoomStatus status;
    private final List<MaintenanceBlock> maintenanceBlocks = new ArrayList<>();

    /** Creates a new room that starts AVAILABLE. */
    public Room(RoomId id, RoomNumber number, RoomType type, Set<Amenity> amenities) {
        this(id, number, type, amenities, RoomStatus.AVAILABLE);
    }

    /** Re-creates a room in a known status, e.g. when loading it from a database. */
    public Room(RoomId id, RoomNumber number, RoomType type, Set<Amenity> amenities, RoomStatus status) {
        // Invariant: a room always has an id, number, type, amenity set and status
        this.id = Objects.requireNonNull(id, "id");
        this.number = Objects.requireNonNull(number, "number");
        this.type = Objects.requireNonNull(type, "type");
        this.status = Objects.requireNonNull(status, "status");
        Objects.requireNonNull(amenities, "amenities");
        this.amenities = amenities.isEmpty() ? EnumSet.noneOf(Amenity.class) : EnumSet.copyOf(amenities);
    }

    // ---- status changes -------------------------------------------------

    /** A guest has checked in. */
    public void occupy() {
        moveTo(RoomStatus.OCCUPIED);
    }

    /** Undo an occupation that never really happened (e.g. check-in reversed). */
    public void vacateUnused() {
        moveTo(RoomStatus.AVAILABLE);
    }

    /** The guest has checked out, so the room needs cleaning. */
    public void markDirty() {
        moveTo(RoomStatus.DIRTY);
    }

    public void startCleaning() {
        moveTo(RoomStatus.CLEANING);
    }

    public void finishCleaning() {
        moveTo(RoomStatus.AVAILABLE);
    }

    public void startMaintenance() {
        moveTo(RoomStatus.MAINTENANCE);
    }

    public void endMaintenance() {
        moveTo(RoomStatus.AVAILABLE);
    }

    private void moveTo(RoomStatus next) {
        // Invariant: status only follows the arrows of the RoomStatus state machine
        if (!status.canMoveTo(next)) {
            throw new DomainException("Room " + number + " cannot go from " + status + " to " + next);
        }
        status = next;
    }

    // ---- planned maintenance ----------------------------------------------

    /** Blocks the room for future dates. Blocks may not overlap each other. */
    public void scheduleMaintenance(MaintenanceBlock block) {
        Objects.requireNonNull(block, "block");
        // Invariant: no two maintenance blocks of one room overlap
        for (MaintenanceBlock existing : maintenanceBlocks) {
            if (existing.period().overlaps(block.period())) {
                throw new DomainException("Room " + number + " already has maintenance during " + existing.period());
            }
        }
        maintenanceBlocks.add(block);
    }

    /** True if planned maintenance falls on any night of the stay. */
    public boolean isBlockedDuring(DateRange stay) {
        return maintenanceBlocks.stream().anyMatch(block -> block.overlaps(stay));
    }

    // ---- queries ------------------------------------------------------------

    /** True if the room can be given to a guest right now (only when AVAILABLE). */
    public boolean isAssignable() {
        return status.isAssignable();
    }

    public boolean hasAllAmenities(Set<Amenity> wanted) {
        return amenities.containsAll(wanted);
    }

    public int floor() {
        return number.floor();
    }

    public RoomId id() {
        return id;
    }

    public RoomNumber number() {
        return number;
    }

    public RoomType type() {
        return type;
    }

    public RoomStatus status() {
        return status;
    }

    public Set<Amenity> amenities() {
        return Set.copyOf(amenities);
    }

    public List<MaintenanceBlock> maintenanceBlocks() {
        return List.copyOf(maintenanceBlocks);
    }

    // ---- identity -----------------------------------------------------------

    /** Two Room objects are the same room if they have the same ID. */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Room other)) return false;
        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "Room " + number + " (" + type + ", " + status + ")";
    }
}
