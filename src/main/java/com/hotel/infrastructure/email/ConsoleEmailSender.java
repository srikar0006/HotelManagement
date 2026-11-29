package com.hotel.infrastructure.email;

import com.hotel.guest.Email;
import com.hotel.notification.EmailSender;

import java.io.PrintStream;
import java.util.Objects;

/**
 * Pretends to send email by printing it. Good enough for the console app and demos.
 */
public final class ConsoleEmailSender implements EmailSender {

    private final PrintStream out;

    public ConsoleEmailSender(PrintStream out) {
        this.out = Objects.requireNonNull(out);
    }

    @Override
    public void send(Email to, String subject, String body) {
        out.println("[EMAIL to " + to + "] " + subject + " - " + body);
    }
}
