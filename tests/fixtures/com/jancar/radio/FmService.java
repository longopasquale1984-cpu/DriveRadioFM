package com.jancar.radio;
import com.jancar.sdk.audio.FakeAudio;
public class FmService {
    public void onCreate() { prepareAudio(); }
    private void prepareAudio() { FakeAudio.requestSource(FakeAudio.SOURCE_RADIO, "fm_radio_on"); }
    public int onStartCommand(int code) {
        switch(code) {
            case -500: return 1;
            case 4: return 2;
            case 7000: FakeAudio.requestSource(7, "radio.source"); return 3;
            default: return exerciseArray()[0];
        }
    }
    public void requestDynamicAudio() { FakeAudio.requestSource(FakeAudio.source, "fm_dynamic"); }
    private short[] exerciseArray() { return new short[]{0x006e, 0x0071, 0x0074, 0x0078, 0x006e, 0x0071, 0x0074, 0x0078}; }
}
