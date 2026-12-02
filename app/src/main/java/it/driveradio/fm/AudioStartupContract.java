package it.driveradio.fm;

/** Validate the locally installed radio/callback contract before session operations. */
final class AudioStartupContract {
    static final String CALLBACK = "com.jancar.services.radio.IRadioCallback";
    static void validate(DexInspector info) {
        RadioReadPolicy.validate(info.descriptors, info.transactions, info.methods);
        String stub = "Lcom/jancar/services/radio/IRadio$Stub;";
        java.util.List<String> radio = info.methods.get("Lcom/jancar/services/radio/IRadio;");
        if (!"1".equals(info.transactions.get(stub + "#open"))
                || !"29".equals(info.transactions.get(stub + "#unMute"))
                || !"2".equals(info.transactions.get(stub + "#close"))
                || !radio.contains("open(Lcom/jancar/services/radio/IRadioCallback;,Ljava/lang/String;) → V")
                || !radio.contains("unMute() → V") || !radio.contains("close() → V"))
            throw new IllegalArgumentException("Contratto di avvio radio diverso: prova non eseguita");
        String cbStub = "Lcom/jancar/services/radio/IRadioCallback$Stub;";
        java.util.List<String> callbacks = info.methods.get("Lcom/jancar/services/radio/IRadioCallback;");
        if (!CALLBACK.equals(info.descriptors.get(cbStub)) || callbacks == null || callbacks.size() != 30)
            throw new IllegalArgumentException("Callback Jancar non verificata");
        for (String signature : callbacks) if (!signature.endsWith(" → V"))
            throw new IllegalArgumentException("Callback Jancar inattesa");
        String[] ordered = {"onSetFreq","onPowerOn","onPowerOff","onFreqChanged","onScanResult","onScanStart","onScanEnd","onScanAbort","onSignalUpdate","suspend","resume","pause","play","playPause","stop","next","prev","quitApp","select","setFavour","onRdsPsChanged","onRdsRtChanged","onRdsMaskChanged","onTuneRotate","scanUp","scanDown","scanAll","setNumberkey","onStereo","onCMDServiceToApp"};
        for (int i = 0; i < ordered.length; i++) if (!Integer.toString(i + 1).equals(info.transactions.get(cbStub + "#" + ordered[i])))
            throw new IllegalArgumentException("Codici callback diversi: prova non eseguita");
    }
}
