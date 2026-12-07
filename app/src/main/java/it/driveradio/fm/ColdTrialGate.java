package it.driveradio.fm;
/** A cold trial needs a stopped OEM package observed before a later full Android boot. */
final class ColdTrialGate {
    enum State { NOT_STOPPED, UNKNOWN_BOOT, NEED_RESTART, READY }
    static State state(boolean stopped, int observedBoot, int currentBoot) {
        if (!stopped) return State.NOT_STOPPED;
        if (observedBoot < 0 || currentBoot < 0) return State.UNKNOWN_BOOT;
        return currentBoot > observedBoot ? State.READY : State.NEED_RESTART;
    }
}
