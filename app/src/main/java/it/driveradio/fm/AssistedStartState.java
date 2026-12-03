package it.driveradio.fm;

/** A bounded, one-shot return after the explicitly requested OEM initialization. */
final class AssistedStartState {
    static final long INITIALIZATION_MS = 4000;
    static final long MAX_LATE_MS = 6000;
    boolean pending;
    boolean claimed;
    long dueAt;
    boolean begin(long now) {
        if (pending) return false;
        pending = true; claimed = false; dueAt = now + INITIALIZATION_MS; return true;
    }
    boolean claimReturn(long now) {
        if (!pending || claimed || now < dueAt) return false;
        if (now > dueAt + MAX_LATE_MS) { cancel(); return false; }
        claimed = true; return true;
    }
    void cancel() { pending = false; claimed = false; dueAt = 0; }
}
