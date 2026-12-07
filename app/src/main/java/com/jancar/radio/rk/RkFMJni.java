package com.jancar.radio.rk;
/** Names and signatures required by the existing driver's exported JNI symbols. */
public final class RkFMJni {
    public native boolean openDev();
    public native boolean closeDev();
    public native boolean powerUp(float mhz);
    public native boolean powerDown(int mode);
    public native boolean tune(float mhz);
    public native int setMute(boolean mute);
}
