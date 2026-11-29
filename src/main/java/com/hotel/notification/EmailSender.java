package com.hotel.notification;

import com.hotel.guest.Email;

/**
 * Port for sending an email. The console version lives in com.hotel.infrastructure.email.
 */
@FunctionalInterface
public interface EmailSender {

    void send(Email to, String subject, String body);
}
