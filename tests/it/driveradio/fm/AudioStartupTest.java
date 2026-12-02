package it.driveradio.fm;

import android.os.*;
import java.util.*;

public final class AudioStartupTest {
    static class Service implements IBinder {
        final List<Integer> calls = new ArrayList<>();
        String descriptor = RadioReadPolicy.DESCRIPTOR;
        boolean unsupported, malformed, denied;
        IBinder receivedCallback;
        String receivedPackage;
        public String getInterfaceDescriptor() { return descriptor; }
        public boolean transact(int code, Parcel request, Parcel reply, int flags) {
            if (!RadioReadPolicy.DESCRIPTOR.equals(request.token) || flags != 0) throw new AssertionError("Transport mismatch");
            if (code != 1 && code != 29 && code != 2) throw new AssertionError("Unexpected operation");
            calls.add(code);
            if (code == 1) { receivedCallback = request.writtenBinder; receivedPackage = request.writtenString; }
            reply.available = malformed ? 4 : 0;
            if (denied) reply.exception = new SecurityException("Denied");
            return !unsupported;
        }
    }
    static void failure(Service service) throws Exception {
        try { AudioStartupTransport.open(service, new Service(), "it.driveradio.fm"); }
        catch (RemoteException | SecurityException expected) { return; }
        throw new AssertionError("Invalid transport accepted");
    }
    public static void main(String[] args) throws Exception {
        Service service = new Service(), callback = new Service();
        AudioStartupTransport.open(service, callback, "it.driveradio.fm");
        AudioStartupTransport.enableAudio(service);
        AudioStartupTransport.close(service);
        if (!service.calls.equals(Arrays.asList(1,29,2)) || service.receivedCallback != callback || !"it.driveradio.fm".equals(service.receivedPackage)) throw new AssertionError("Wrong session sequence or client identity");
        Service other = new Service(); other.descriptor = "other.IRadio"; failure(other);
        if (!other.calls.isEmpty()) throw new AssertionError("Wrote to wrong service");
        for (int mode = 0; mode < 3; mode++) { Service bad = new Service(); bad.unsupported = mode == 0; bad.malformed = mode == 1; bad.denied = mode == 2; failure(bad); }
        try { AudioStartupTransport.open(service, callback, "com.jancar.radio"); throw new AssertionError("Spoofed package accepted"); } catch (IllegalArgumentException expected) { }
        if (Parcel.obtained != Parcel.recycled) throw new AssertionError("Parcel leak");
        DexInspector info = new DexInspector(); String stub = "Lcom/jancar/services/radio/IRadio$Stub;", cb = "Lcom/jancar/services/radio/IRadioCallback$Stub;";
        info.descriptors.put(stub, RadioReadPolicy.DESCRIPTOR); info.descriptors.put(cb, AudioStartupContract.CALLBACK);
        for (String[] pair : new String[][]{{"getFreq","4"},{"getBand","6"},{"open","1"},{"unMute","29"},{"close","2"}}) info.transactions.put(stub + "#" + pair[0], pair[1]);
        info.methods.put("Lcom/jancar/services/radio/IRadio;", Arrays.asList("getFreq() → I","getBand() → I","open(Lcom/jancar/services/radio/IRadioCallback;,Ljava/lang/String;) → V","unMute() → V","close() → V"));
        String[] ordered = {"onSetFreq","onPowerOn","onPowerOff","onFreqChanged","onScanResult","onScanStart","onScanEnd","onScanAbort","onSignalUpdate","suspend","resume","pause","play","playPause","stop","next","prev","quitApp","select","setFavour","onRdsPsChanged","onRdsRtChanged","onRdsMaskChanged","onTuneRotate","scanUp","scanDown","scanAll","setNumberkey","onStereo","onCMDServiceToApp"};
        List<String> signatures = new ArrayList<>();
        for (int i = 0; i < ordered.length; i++) { info.transactions.put(cb + "#" + ordered[i], Integer.toString(i + 1)); signatures.add(ordered[i] + "() → V"); }
        info.methods.put("Lcom/jancar/services/radio/IRadioCallback;", signatures);
        AudioStartupContract.validate(info);
        info.transactions.put(stub + "#unMute", "28");
        try { AudioStartupContract.validate(info); throw new AssertionError("Mute substituted for unMute"); } catch (IllegalArgumentException expected) { }
        info.transactions.put(stub + "#unMute", "29"); info.transactions.put(cb + "#onPowerOn", "31");
        try { AudioStartupContract.validate(info); throw new AssertionError("Wrong callback transaction accepted"); } catch (IllegalArgumentException expected) { }
        System.out.println("Session contract and transport checks passed; audible hardware output still requires device test");
    }
}
