package it.driveradio.fm;
/** Classifies evidence; a full reboot is informational, never required for the stopped-app trial. */
final class ColdTrialGate {
    enum State { NOT_STOPPED, READY_AFTER_STOP, READY_AFTER_RESTART }
    static State state(boolean stopped, int observedBoot, int currentBoot) {
        if (!stopped) return State.NOT_STOPPED;
        if (observedBoot >= 0 && currentBoot > observedBoot) return State.READY_AFTER_RESTART;
        return State.READY_AFTER_STOP;
    }
    static String qualification(State state) {
        if (state == State.NOT_STOPPED) return "Jancar non risulta in arresto forzato: prova non valida.";
        if (state == State.READY_AFTER_RESTART) return "Riavvio osservato con Jancar arrestata. Il solo esito di ascolto non dimostra l'avvio autonomo completo o l'isolamento del firmware.";
        return "Prova dopo arresto forzato. L'hardware potrebbe essere gia inizializzato: non dimostra l'avvio autonomo completo.";
    }
}
