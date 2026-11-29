package com.hotel.api.dto;

import com.hotel.housekeeping.HousekeepingTask;
import com.hotel.staff.StaffId;

import java.time.Instant;

/**
 * A cleaning task for one room.
 */
public record HousekeepingTaskDto(String roomId, int roomNumber, String status, String assignedTo, Instant createdAt) {

    public static HousekeepingTaskDto from(HousekeepingTask task) {
        return new HousekeepingTaskDto(task.roomId().value(), task.roomNumber().value(), task.status().name(),
                task.assignedTo().map(StaffId::value).orElse(null), task.createdAt());
    }
}
