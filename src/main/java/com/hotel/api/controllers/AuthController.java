package com.hotel.api.controllers;

import com.hotel.api.auth.AuthInterceptor;
import com.hotel.api.auth.TokenService;
import com.hotel.api.dto.LoginRequest;
import com.hotel.api.dto.LoginResponse;
import com.hotel.api.dto.StaffDto;
import com.hotel.staff.Staff;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Login / who-am-I / logout with a simple bearer token.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final TokenService tokens;

    public AuthController(TokenService tokens) {
        this.tokens = tokens;
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest body) {
        String token = tokens.login(body.username(), body.password());
        Staff staff = tokens.staffFor(token).orElseThrow();
        return new LoginResponse(token, StaffDto.from(staff));
    }

    @GetMapping("/me")
    public StaffDto me(@RequestAttribute(AuthInterceptor.STAFF) Staff staff) {
        return StaffDto.from(staff);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestAttribute(AuthInterceptor.TOKEN) String token) {
        tokens.logout(token);
        return ResponseEntity.noContent().build();
    }
}
