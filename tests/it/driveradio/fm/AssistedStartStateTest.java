package it.driveradio.fm;
public final class AssistedStartStateTest {
    public static void main(String[] args) {
        AssistedStartState s = new AssistedStartState();
        if (!s.begin(100) || s.begin(200)) throw new AssertionError("Duplicate launch allowed");
        if (s.claimReturn(3999) || !s.claimReturn(4100) || s.claimReturn(4101)) throw new AssertionError("Return timing or repeat");
        s.cancel();
        if (s.claimReturn(4200)) throw new AssertionError("Return after exit");
        s.begin(5000); s.cancel();
        if (s.claimReturn(9000)) throw new AssertionError("Return after manual foreground restoration");
        s.begin(10000);
        if (s.claimReturn(21000) || s.pending) throw new AssertionError("Delayed task stole foreground after timeout");
        AssistedStartState restored = new AssistedStartState();
        s.begin(22000); restored.pending = s.pending; restored.claimed = s.claimed; restored.dueAt = s.dueAt;
        if (!restored.claimReturn(26000) || restored.begin(26001)) throw new AssertionError("Recreation must retain one-shot state");
        System.out.println("Assisted start: single return, cancellation, stale timers and restored state verified");
    }
}
