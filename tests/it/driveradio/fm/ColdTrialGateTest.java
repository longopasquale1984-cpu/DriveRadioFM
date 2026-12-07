package it.driveradio.fm;
public final class ColdTrialGateTest {
    public static void main(String[] args) {
        require(ColdTrialGate.state(false,3,4)==ColdTrialGate.State.NOT_STOPPED);
        require(ColdTrialGate.state(true,-1,4)==ColdTrialGate.State.UNKNOWN_BOOT);
        require(ColdTrialGate.state(true,3,-1)==ColdTrialGate.State.UNKNOWN_BOOT);
        require(ColdTrialGate.state(true,3,3)==ColdTrialGate.State.NEED_RESTART);
        require(ColdTrialGate.state(true,4,3)==ColdTrialGate.State.NEED_RESTART);
        require(ColdTrialGate.state(true,3,4)==ColdTrialGate.State.READY);
        require(ColdTrialGate.state(false,3,100)==ColdTrialGate.State.NOT_STOPPED);
        System.out.println("Cold trial gate verified: force-stop required, same-boot/unknown/rollback rejected, later full boot accepted, OEM reactivation invalidates proof.");
    }
    static void require(boolean valid) { if(!valid)throw new AssertionError(); }
}
