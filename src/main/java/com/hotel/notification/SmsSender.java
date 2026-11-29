package com.hotel.notification;

import com.hotel.guest.PhoneNumber;

/**
 * Port for sending a text message.
 */
@FunctionalInterface
public interface SmsSender {

    void send(PhoneNumber to, String text);
}
