package com.jancar.services.radio;

/** Synthetic fixture only; not included in the APK and never connected to hardware. */
public interface IRadio {
    void open(String packageName);
    void close();
    int getFreq();
    void unMute();
    abstract class Stub implements IRadio {
        public static final String DESCRIPTOR = "com.jancar.services.radio.IRadio";
        public static final int TRANSACTION_open = 1;
        public static final int TRANSACTION_close = 2;
        public static final int TRANSACTION_getFreq = 4;
        public static final int TRANSACTION_unMute = 29;
        public static final int TEST_NEGATIVE = -2;
    }
}
