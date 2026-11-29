package com.hotel.api.controllers;

import com.hotel.api.StaffGuard;
import com.hotel.api.auth.AuthInterceptor;
import com.hotel.api.dto.RoomDto;
import com.hotel.common.DateRange;
import com.hotel.common.NotFoundException;
import com.hotel.room.RoomNumber;
import com.hotel.room.RoomRepository;
import com.hotel.room.RoomSearchCriteria;
import com.hotel.room.RoomType;
import com.hotel.staff.Staff;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Rooms: the full list (for the room board) and a search for free rooms.
 */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomRepository rooms;
    private final StaffGuard guard;

    public RoomController(RoomRepository rooms, StaffGuard guard) {
        this.rooms = rooms;
        this.guard = guard;
    }

    /** Every room with its current status. Any logged-in staff member may look. */
    @GetMapping
    public List<RoomDto> all() {
        return rooms.findAll().stream().map(RoomDto::from).toList();
    }

    @GetMapping("/{number}")
    public RoomDto one(@PathVariable int number) {
        return rooms.findByNumber(RoomNumber.of(number)).map(RoomDto::from)
                .orElseThrow(() -> new NotFoundException("No room " + number));
    }

    /** Free rooms, e.g. /api/rooms/available?checkIn=2027-01-14&checkOut=2027-01-16&guests=2&type=DOUBLE */
    @GetMapping("/available")
    public List<RoomDto> available(@RequestAttribute(AuthInterceptor.STAFF) Staff staff,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkIn,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkOut,
                                   @RequestParam(defaultValue = "1") int guests,
                                   @RequestParam(required = false) RoomType type,
                                   @RequestParam(defaultValue = "false") boolean extraBed) {
        RoomSearchCriteria criteria = new RoomSearchCriteria(DateRange.of(checkIn, checkOut), guests, type, null, extraBed);
        return guard.bookingsFor(staff).searchAvailable(criteria).stream().map(RoomDto::from).toList();
    }
}
