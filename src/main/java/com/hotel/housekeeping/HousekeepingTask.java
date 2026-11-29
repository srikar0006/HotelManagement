package com.hotel.housekeeping;

import com.hotel.common.DomainException;
import com.hotel.room.RoomId;
import com.hotel.room.RoomNumber;
import com.hotel.staff.StaffId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * "Clean room 204": created when a guest checks out, started by a housekeeper, then marked done.
 */
public final class HousekeepingTask {

    private final RoomId roomId;
    private final RoomNumber roomNumber;
    private final Instant createdAt;
    private TaskStatus status = TaskStatus.PENDING;
    private StaffId assignedTo;

    public HousekeepingTask(RoomId roomId, RoomNumber roomNumber, Instant createdAt) {
        this.roomId = Objects.requireNonNull(roomId);
        this.roomNumber = Objects.requireNonNull(roomNumber);
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    /** A housekeeper starts cleaning. */
    public void start(StaffId housekeeper) {
        // Invariant: only a PENDING task can be started, and always by someone
        if (status != TaskStatus.PENDING) {
            throw new DomainException("Task for room " + roomNumber + " is " + status + ", cannot start it");
        }
        assignedTo = Objects.requireNonNull(housekeeper, "housekeeper");
        status = TaskStatus.IN_PROGRESS;
    }

    public void complete() {
        // Invariant: only a task that was started can be completed
        if (status != TaskStatus.IN_PROGRESS) {
            throw new DomainException("Task for room " + roomNumber + " is " + status + ", cannot complete it");
        }
        status = TaskStatus.DONE;
    }

    public boolean isOpen() {
        return status != TaskStatus.DONE;
    }

    public RoomId roomId() {
        return roomId;
    }

    public RoomNumber roomNumber() {
        return roomNumber;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public TaskStatus status() {
        return status;
    }

    public Optional<StaffId> assignedTo() {
        return Optional.ofNullable(assignedTo);
    }
}
