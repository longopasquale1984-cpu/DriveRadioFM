package it.driveradio.fm;
public final class ColdTrialGateTest {
    public static void main(String[] args) {
        require(ColdTrialGate.state(false,3,4)==ColdTrialGate.State.NOT_STOPPED);
        require(ColdTrialGate.state(true,-1,4)==ColdTrialGate.State.READY_AFTER_STOP);
        require(ColdTrialGate.state(true,3,-1)==ColdTrialGate.State.READY_AFTER_STOP);
        require(ColdTrialGate.state(true,3,3)==ColdTrialGate.State.READY_AFTER_STOP);
        require(ColdTrialGate.state(true,4,3)==ColdTrialGate.State.READY_AFTER_STOP);
        require(ColdTrialGate.state(true,3,4)==ColdTrialGate.State.READY_AFTER_RESTART);
        require(ColdTrialGate.state(false,3,100)==ColdTrialGate.State.NOT_STOPPED);
        require(ColdTrialGate.qualification(ColdTrialGate.State.READY_AFTER_STOP).contains("non dimostra l'avvio autonomo"));
        require(ColdTrialGate.qualification(ColdTrialGate.State.READY_AFTER_RESTART).contains("non dimostra l'avvio autonomo"));
        System.out.println("Stopped-app trial verified: same-boot and unknown boot counters do not block; OEM reactivation blocks; all accepted results retain startup-independence limits.");
    }
    static void require(boolean valid) { if(!valid)throw new AssertionError(); }
}
