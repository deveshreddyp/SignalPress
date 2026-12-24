package studio.signalpress;

import static studio.signalpress.FrameGate.Decision.*;

/** Run with assertions enabled. No camera, network or credentials required. */
public final class FrameGateTest {
    public static void main(String[] args) {
        if (!FrameGateTest.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions with -ea");
        FrameGate gate = new FrameGate();
        assert gate.check(-1) == DROP;
        assert gate.check(0) == SEND;
        gate.accepted();
        assert gate.check(0) == DROP;
        assert gate.check(100) == SEND;
        assert gate.check(99) == DROP;
        assert gate.check(200) == SEND;
        gate.accepted();
        assert gate.check(2_000_200L) == SEND;
        assert gate.check(2_000_201L) == RESTART;
        gate = new FrameGate();
        assert gate.check(42) == SEND;
        gate.accepted();
        for (int i=1; i<12; i++) assert gate.check(42) == DROP;
        assert gate.check(42) == RESTART;
        gate = new FrameGate();
        assert gate.check(5) == SEND;
        for (int i=0; i<3; i++) assert gate.skip("FRAME_CONVERSION_FAILED");
        assert !gate.skip("FRAME_CONVERSION_FAILED");
        assert gate.check(6) == SEND;
        gate.accepted();
        assert gate.skip("NON_MONOTONIC_TIMESTAMP");
        assert !gate.skip("INPUT_UNAVAILABLE");
        assert !gate.skip("UNKNOWN");
        System.out.println("FrameGate checks passed");
    }
}
