package xo.server;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Minimal console logger with time stamp and thread name.
 * Showing the thread name makes the multithreading visible during a demo.
 */
public final class ServerLog {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static volatile boolean quiet;

    private ServerLog() {
    }

    /** Disables output (used by automated tests). */
    public static void setQuiet(boolean value) {
        quiet = value;
    }

    public static void info(String tag, String message) {
        if (!quiet) {
            System.out.printf("%s [%-5s] [%s] %s%n", LocalTime.now().format(TIME), tag,
                    Thread.currentThread().getName(), message);
        }
    }

    public static void error(String tag, String message) {
        if (!quiet) {
            System.err.printf("%s [%-5s] [%s] ERROR %s%n", LocalTime.now().format(TIME), tag,
                    Thread.currentThread().getName(), message);
        }
    }
}
