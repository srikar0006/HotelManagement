package com.hotel.scheduler;

import java.time.Duration;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Base class for background jobs run by a ScheduledExecutorService (Template Method: subclasses
 * only write runOnce()). Important detail: if a periodic task throws, the executor silently
 * stops running it for ever - so run() catches everything and just logs it.
 */
public abstract class ScheduledJob implements Runnable {

    /** One pass of the job's work. Returns how many items it handled (for logging/tests). */
    public abstract int runOnce();

    public abstract String name();

    @Override
    public final void run() {
        try {
            int handled = runOnce();
            if (handled > 0) {
                System.out.println("[" + name() + "] handled " + handled);
            }
        } catch (RuntimeException e) {
            System.err.println("[" + name() + "] failed this time, will retry next run: " + e.getMessage());
        }
    }

    /** Runs this job every "period", starting after one period. */
    public ScheduledFuture<?> scheduleOn(ScheduledExecutorService scheduler, Duration period) {
        long millis = period.toMillis();
        return scheduler.scheduleAtFixedRate(this, millis, millis, TimeUnit.MILLISECONDS);
    }
}
