package com.hotel.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Starts the REST API (Spring Boot) on http://localhost:8080.
 * Only com.hotel.app and com.hotel.api are scanned; the domain has no Spring annotations at all.
 */
@SpringBootApplication(scanBasePackages = {"com.hotel.app", "com.hotel.api"})
public class HotelApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(HotelApiApplication.class, args);
    }
}
