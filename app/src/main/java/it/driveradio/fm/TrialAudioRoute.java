package it.driveradio.fm;

import android.content.Context;
import android.media.AudioManager;

/** Only the transient Rockchip bypass branch found in RKAudioStream. No recording or properties. */
final class TrialAudioRoute {
    static boolean current(Context context) {
        AudioManager audio = (AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
        String value = audio.getParameters("HDMIin_enable");
        if (value != null) for (String part : value.split(";")) {
            String entry = part.trim();
            if (entry.equals("HDMIin_enable=true") || entry.equals("HDMIin_enable=1")) return true;
        }
        return false;
    }
    static void apply(Context context, boolean enable) {
        AudioManager audio = (AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
        if (enable) audio.setParameters("HDMIin_enable=true");
        else audio.setParameters("HDMIin_enable=false");
    }
}
