package studio.signalpress;

/** A gate belongs to one start. No queued frame survives a stop or a source change. */
public final class SessionGate {
    private volatile boolean started, ended;
    private volatile int count;
    public void started() { started = true; }
    public void close() { ended = true; }
    public boolean maySend(String status, boolean current) {
        return current && started && !ended && "RUNNING".equals(status);
    }
    public void accepted() { count++; }
    public int acceptedCount() { return count; }
    // Only keep categories, never log raw SDK error messages.
    public static String classify(String message) {
        if (message != null && message.startsWith("The custom input is inactive")) return "INACTIVE_INPUT";
        if ("The session is not running.".equals(message)) return "NO_SESSION";
        return "STATE_REJECTED";
    }
}
