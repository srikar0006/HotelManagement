package com.hotel.api.controllers;

import com.hotel.api.StaffGuard;
import com.hotel.api.auth.AuthInterceptor;
import com.hotel.api.dto.HousekeepingTaskDto;
import com.hotel.common.NotFoundException;
import com.hotel.housekeeping.HousekeepingService;
import com.hotel.room.RoomId;
import com.hotel.room.RoomNumber;
import com.hotel.room.RoomRepository;
import com.hotel.staff.Role;
import com.hotel.staff.Staff;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Cleaning tasks: list them, start cleaning a room, finish cleaning it.
 */
@RestController
@RequestMapping("/api/housekeeping")
public class HousekeepingController {

    private final HousekeepingService housekeeping;
    private final RoomRepository rooms;
    private final StaffGuard guard;

    public HousekeepingController(HousekeepingService housekeeping, RoomRepository rooms, StaffGuard guard) {
        this.housekeeping = housekeeping;
        this.rooms = rooms;
        this.guard = guard;
    }

    @GetMapping("/tasks")
    public List<HousekeepingTaskDto> openTasks(@RequestAttribute(AuthInterceptor.STAFF) Staff staff) {
        return housekeeping.openTasks().stream().map(HousekeepingTaskDto::from).toList();
    }

    @PostMapping("/rooms/{number}/start")
    public HousekeepingTaskDto start(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable int number) {
        guard.require(staff, Role.Permission.HOUSEKEEPING, "start cleaning room " + number);
        return HousekeepingTaskDto.from(housekeeping.start(roomId(number), staff.id()));
    }

    @PostMapping("/rooms/{number}/complete")
    public HousekeepingTaskDto complete(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @PathVariable int number) {
        guard.require(staff, Role.Permission.HOUSEKEEPING, "finish cleaning room " + number);
        return HousekeepingTaskDto.from(housekeeping.complete(roomId(number)));
    }

    private RoomId roomId(int number) {
        return rooms.findByNumber(RoomNumber.of(number)).orElseThrow(() -> new NotFoundException("No room " + number)).id();
    }
}
