package studio.signalpress;

/** One instance for each stream. Only the serial camera worker accesses it. */
public final class FrameGate {
    public enum Decision { SEND, DROP, RESTART }
    private long accepted = -1;
    private long attempted = -1;
    private int repeats = 0;
    private int badFrames = 0;
    public Decision check(long timestampUs) {
        if (accepted >= 0 && timestampUs > accepted && timestampUs - accepted > 2_000_000L)
            return Decision.RESTART;
        if (timestampUs < 0 || timestampUs <= attempted)
            return ++repeats >= 12 ? Decision.RESTART : Decision.DROP;
        repeats = 0;
        attempted = timestampUs;
        return Decision.SEND;
    }
    public void accepted() { accepted = attempted; badFrames = 0; }
    public boolean skip(String code) {
        if (!"NON_MONOTONIC_TIMESTAMP".equals(code) && !"FRAME_CONVERSION_FAILED".equals(code))
            return false;
        return ++badFrames <= 3;
    }
}
