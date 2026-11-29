package app.morphe.extension.shared;

public final class Logger {
    public interface LogMessage {
        String get();
    }

    public static void printDebug(LogMessage message) {
    }

    public static void printException(LogMessage message, Throwable error) {
        throw new AssertionError(message.get(), error);
    }
}
