package it.driveradio.fm;

import android.os.*;
import java.util.*;

public final class RadioFrequencyReaderTest {
    static class Service implements IBinder {
        final List<Integer> calls = new ArrayList<>();
        String descriptor = RadioReadPolicy.DESCRIPTOR;
        boolean unsupported, malformed, denied;
        int frequency = 10530;
        public String getInterfaceDescriptor() { return descriptor; }
        public boolean transact(int code, Parcel request, Parcel reply, int flags) {
            if (!RadioReadPolicy.DESCRIPTOR.equals(request.token) || flags != 0) throw new AssertionError("Transport mismatch");
            if (code != 4 && code != 6) throw new AssertionError("Non-getter transaction " + code);
            calls.add(code);
            reply.result = code == 4 ? frequency : 1;
            if (malformed) reply.available = 8;
            if (denied) reply.exception = new SecurityException("Permission denied");
            return !unsupported;
        }
    }
    static void expectFailure(Service service) throws Exception {
        try { RadioFrequencyReader.read(service); } catch (RemoteException | SecurityException expected) { return; }
        throw new AssertionError("Invalid vendor reply accepted");
    }
    public static void main(String[] args) throws Exception {
        Service good = new Service();
        if (!Arrays.equals(new int[]{10530, 1}, RadioFrequencyReader.read(good)) || !good.calls.equals(Arrays.asList(4, 6))) throw new AssertionError("Getter results");
        Service controls = new Service(); controls.frequency = 105300;
        if (RadioFrequencyReader.read(controls)[0] != 105300) throw new AssertionError("Initial displayed station");
        controls.frequency = 102800; // Change by external steering/head-unit controls, with no tuning request from DriveRadio.
        if (RadioFrequencyReader.read(controls)[0] != 102800 || !controls.calls.equals(Arrays.asList(4, 6, 4, 6)))
            throw new AssertionError("External frequency change not observed using getters only");
        Service wrong = new Service(); wrong.descriptor = "other.IRadio"; expectFailure(wrong);
        if (!wrong.calls.isEmpty()) throw new AssertionError("Called a different interface");
        for (int mode = 0; mode < 3; mode++) {
            Service bad = new Service(); bad.unsupported = mode == 0; bad.malformed = mode == 1; bad.denied = mode == 2;
            expectFailure(bad);
            if (!bad.calls.equals(Arrays.asList(4))) throw new AssertionError("Continued after failed getter");
        }
        if (Parcel.obtained != Parcel.recycled) throw new AssertionError("Parcel leak on failure");
        String stub = "Lcom/jancar/services/radio/IRadio$Stub;";
        Map<String,String> descriptors = new HashMap<>(), transactions = new HashMap<>();
        Map<String,List<String>> methods = new HashMap<>();
        descriptors.put(stub, RadioReadPolicy.DESCRIPTOR);
        transactions.put(stub + "#getFreq", "4"); transactions.put(stub + "#getBand", "6");
        methods.put("Lcom/jancar/services/radio/IRadio;", Arrays.asList("getFreq() → I", "getBand() → I"));
        RadioReadPolicy.validate(descriptors, transactions, methods);
        for (String invalid : new String[]{"3", "CONFLITTO [4] / [3]", "", "29"}) {
            transactions.put(stub + "#getFreq", invalid);
            try { RadioReadPolicy.validate(descriptors, transactions, methods); throw new AssertionError("Unsafe metadata accepted"); }
            catch (IllegalArgumentException expected) { }
        }
        if (!RadioReadPolicy.formatFrequency(10530).startsWith("105.30 MHz") || !RadioReadPolicy.formatFrequency(105300).startsWith("105.30 MHz")
                || !RadioReadPolicy.formatFrequency(105300000).startsWith("105.30 MHz") || !RadioReadPolicy.formatFrequency(0).startsWith("Formato non riconosciuto")) throw new AssertionError("Display scales");
        System.out.println("Read-only getter tests passed, including failure paths and wrong firmware rejection");
    }
}
