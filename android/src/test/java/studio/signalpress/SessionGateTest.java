package studio.signalpress;

public final class SessionGateTest {
    public static void main(String[] args) {
        if (!SessionGateTest.class.desiredAssertionStatus()) throw new IllegalStateException("Enable assertions with -ea");
        SessionGate gate = new SessionGate();
        assert !gate.maySend("RUNNING", true);
        gate.started();
        for (String state: new String[]{null,"IDLE","STARTING","STOPPING","ERROR","UNKNOWN"})
            assert !gate.maySend(state, true);
        assert !gate.maySend("RUNNING",false);
        assert gate.maySend("RUNNING",true);
        gate.accepted();
        assert gate.acceptedCount()==1;
        gate.close();
        gate.started();
        assert !gate.maySend("RUNNING",true);
        assert SessionGate.classify("The custom input is inactive. More text").equals("INACTIVE_INPUT");
        assert SessionGate.classify("The session is not running.").equals("NO_SESSION");
        assert SessionGate.classify("secret").equals("STATE_REJECTED");
        assert SessionGate.classify(null).equals("STATE_REJECTED");
        System.out.println("SessionGate checks passed");
    }
}
