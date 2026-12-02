package it.driveradio.fm;

import android.os.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class RadioTuningProbeTest {
    static class Service implements IBinder {
        final List<Integer> calls = new ArrayList<>();
        int current = 102800, band = 1, sent, writes;
        boolean ignoreWrite, unsupported, malformed, cancelDuringRead;
        AtomicBoolean cancellation;
        public String getInterfaceDescriptor() { return RadioReadPolicy.DESCRIPTOR; }
        public boolean transact(int code, Parcel request, Parcel reply, int flags) {
            if (!RadioReadPolicy.DESCRIPTOR.equals(request.token) || flags != 0) throw new AssertionError("Transport mismatch");
            calls.add(code);
            if (code == 4) reply.result = current;
            else if (code == 6) { reply.result = band; if (cancelDuringRead) cancellation.set(true); }
            else if (code == 3) {
                writes++; sent = request.writtenInt;
                if (!unsupported && !ignoreWrite) current = sent;
                reply.available = malformed ? 4 : 0;
                return !unsupported;
            } else throw new AssertionError("Unexpected operation " + code);
            return true;
        }
    }
    static void denied(Service s, int target, AtomicBoolean cancelled) throws Exception {
        try { RadioTuningProbe.tune(s, target, cancelled); }
        catch (IllegalArgumentException | IllegalStateException | RemoteException expected) { return; }
        throw new AssertionError("Request should be rejected");
    }
    public static void main(String[] args) throws Exception {
        Service success = new Service();
        int[] actual = RadioTuningProbe.tune(success, 105300, new AtomicBoolean());
        if (!Arrays.equals(actual, new int[]{105300, 1}) || success.sent != 105300 || success.writes != 1
                || !success.calls.equals(Arrays.asList(4, 6, 3, 4, 6))) throw new AssertionError("Single tuning sequence");
        Service ignored = new Service(); ignored.ignoreWrite = true;
        int[] unchanged = RadioTuningProbe.tune(ignored, 105300, new AtomicBoolean());
        if (unchanged[0] != 102800 || ignored.writes != 1) throw new AssertionError("Requested frequency substituted for actual");
        for (int target : new int[]{0, 10530, 87400, 108100, 105350}) {
            Service bad = new Service(); denied(bad, target, new AtomicBoolean());
            if (!bad.calls.isEmpty()) throw new AssertionError("Invalid target contacted service");
        }
        for (int mode = 0; mode < 4; mode++) {
            Service bad = new Service(); AtomicBoolean cancelled = new AtomicBoolean(mode == 2);
            if (mode == 0) bad.band = 0;
            if (mode == 1) bad.current = 10530;
            if (mode == 3) { bad.cancelDuringRead = true; bad.cancellation = cancelled; }
            denied(bad, 105300, cancelled);
            if (bad.writes != 0) throw new AssertionError("Wrote in wrong band/units or after cancellation");
        }
        for (int mode = 0; mode < 2; mode++) {
            Service bad = new Service(); bad.unsupported = mode == 0; bad.malformed = mode == 1;
            denied(bad, 105300, new AtomicBoolean());
            if (bad.writes != 1 || !bad.calls.equals(Arrays.asList(4, 6, 3))) throw new AssertionError("Retry after failed tuning");
        }
        DexInspector info = new DexInspector();
        String owner = "Lcom/jancar/services/radio/IRadio$Stub;";
        info.descriptors.put(owner, RadioReadPolicy.DESCRIPTOR);
        info.transactions.put(owner + "#getFreq", "4"); info.transactions.put(owner + "#getBand", "6"); info.transactions.put(owner + "#setFreq", "3");
        info.methods.put("Lcom/jancar/services/radio/IRadio;", Arrays.asList("getFreq() → I", "getBand() → I", "setFreq(I) → V"));
        RadioReadPolicy.validateTuning(info);
        info.transactions.put(owner + "#setFreq", "29");
        try { RadioReadPolicy.validateTuning(info); throw new AssertionError("Wrong tuning metadata accepted"); } catch (IllegalArgumentException expected) { }
        if (Parcel.obtained != Parcel.recycled) throw new AssertionError("Parcel leak");
        System.out.println("Tuning probe checks passed: no audio commands, one setter, actual readback, cancellation and unit guards");
    }
}
