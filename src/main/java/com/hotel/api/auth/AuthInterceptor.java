package com.hotel.api.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Runs before every /api request (except login): reads the Bearer token and puts the logged-in
 * Staff into the request, where controllers pick it up with @RequestAttribute("staff").
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    public static final String STAFF = "staff";
    public static final String TOKEN = "token";
    private static final String BEARER = "Bearer ";

    private final TokenService tokens;

    public AuthInterceptor(TokenService tokens) {
        this.tokens = tokens;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (CorsUtils.isPreFlightRequest(request)) {
            return true; // the browser's CORS check carries no token
        }
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith(BEARER)) {
            throw new UnauthorizedException("Please log in (missing 'Authorization: Bearer <token>' header)");
        }
        String token = header.substring(BEARER.length()).trim();
        request.setAttribute(STAFF, tokens.staffFor(token)
                .orElseThrow(() -> new UnauthorizedException("Your session has expired, please log in again")));
        request.setAttribute(TOKEN, token);
        return true;
    }
}
