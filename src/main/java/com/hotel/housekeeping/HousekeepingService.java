package com.hotel.housekeeping;

import com.hotel.common.DomainException;
import com.hotel.common.NotFoundException;
import com.hotel.notification.CheckedOut;
import com.hotel.notification.DomainEvent;
import com.hotel.notification.EventListener;
import com.hotel.room.Room;
import com.hotel.room.RoomId;
import com.hotel.room.RoomRepository;
import com.hotel.room.RoomStatus;
import com.hotel.staff.StaffId;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Turns check-outs into cleaning tasks and moves the room through DIRTY -> CLEANING -> AVAILABLE
 * as the housekeeper starts and finishes.
 */
public final class HousekeepingService implements EventListener {

    private final RoomRepository rooms;
    private final Clock clock;
    private final List<HousekeepingTask> tasks = new ArrayList<>();

    public HousekeepingService(RoomRepository rooms, Clock clock) {
        this.rooms = Objects.requireNonNull(rooms);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public void on(DomainEvent event) {
        if (event instanceof CheckedOut checkedOut) {
            createTask(checkedOut.roomId());
        }
    }

    public synchronized HousekeepingTask createTask(RoomId roomId) {
        Room room = findRoom(roomId);
        // Invariant: a room has at most one open cleaning task
        if (openTaskFor(roomId) != null) {
            throw new DomainException("Room " + room.number() + " already has an open cleaning task");
        }
        HousekeepingTask task = new HousekeepingTask(roomId, room.number(), clock.instant());
        tasks.add(task);
        return task;
    }

    /** The housekeeper starts: task IN_PROGRESS, room CLEANING. */
    public synchronized HousekeepingTask start(RoomId roomId, StaffId housekeeper) {
        HousekeepingTask task = requireOpenTask(roomId);
        Room room = findRoom(roomId);
        // Check the room first so a failure changes nothing.
        if (!room.status().canMoveTo(RoomStatus.CLEANING)) {
            throw new DomainException("Room " + room.number() + " is " + room.status() + ", cannot start cleaning");
        }
        task.start(housekeeper);
        room.startCleaning();
        rooms.save(room);
        return task;
    }

    /** The housekeeper finishes: task DONE, room AVAILABLE. */
    public synchronized HousekeepingTask complete(RoomId roomId) {
        HousekeepingTask task = requireOpenTask(roomId);
        Room room = findRoom(roomId);
        task.complete();
        room.finishCleaning();
        rooms.save(room);
        return task;
    }

    public synchronized List<HousekeepingTask> openTasks() {
        return tasks.stream().filter(HousekeepingTask::isOpen).toList();
    }

    public synchronized List<HousekeepingTask> allTasks() {
        return List.copyOf(tasks);
    }

    private HousekeepingTask openTaskFor(RoomId roomId) {
        return tasks.stream().filter(t -> t.isOpen() && t.roomId().equals(roomId)).findFirst().orElse(null);
    }

    private HousekeepingTask requireOpenTask(RoomId roomId) {
        HousekeepingTask task = openTaskFor(roomId);
        if (task == null) {
            throw new NotFoundException("No open cleaning task for room " + roomId);
        }
        return task;
    }

    private Room findRoom(RoomId roomId) {
        return rooms.findById(roomId).orElseThrow(() -> new NotFoundException("No room with id " + roomId));
    }
}
