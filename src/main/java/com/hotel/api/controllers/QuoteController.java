package com.hotel.api.controllers;

import com.hotel.api.StaffGuard;
import com.hotel.api.auth.AuthInterceptor;
import com.hotel.api.dto.BookingRequestDto;
import com.hotel.api.dto.QuoteDto;
import com.hotel.staff.Staff;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Price quotes: what a stay would cost, without booking anything.
 */
@RestController
@RequestMapping("/api/quotes")
public class QuoteController {

    private final StaffGuard guard;

    public QuoteController(StaffGuard guard) {
        this.guard = guard;
    }

    @PostMapping
    public QuoteDto quote(@RequestAttribute(AuthInterceptor.STAFF) Staff staff, @RequestBody BookingRequestDto body) {
        return QuoteDto.from(guard.bookingsFor(staff).quote(body.toDomain()));
    }
}
