package com.jancar.sdk.audio;
public final class FakeAudio {
    public static final int SOURCE_RADIO = 7;
    public static int source;
    public static String label;
    public static void requestSource(int value, String name) { source = value; label = name; }
    public static void unused() { }
}
