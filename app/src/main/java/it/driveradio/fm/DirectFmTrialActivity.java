package it.driveradio.fm;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioManager;
import android.os.*;
import android.widget.*;
import com.jancar.radio.rk.RkFMJni;
import java.util.Locale;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Manual, time-limited hardware trial in a separate private process. Not the default FM backend. */
public final class DirectFmTrialActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final AtomicBoolean stopping = new AtomicBoolean();
    private final StringBuilder journal = new StringBuilder();
    private RkFMJni driver;
    private boolean opened, powerAttempted, priorBypass, focusGranted;
    private volatile boolean ready;
    private int frequency;
    private TextView status, value, time;
    private Button lower, higher, heard;
    private long deadline;
    private AudioManager audio;
    private final AudioManager.OnAudioFocusChangeListener focus = change -> {
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            ui.post(() -> stopTrial(false, "Prova interrotta per cambio della sorgente audio"));
    };
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (!ColdTrialPreparation.ready(this)) { setResult(RESULT_CANCELED); finish(); return; }
        log("Prova dopo arresto forzato: avvio autonomo completo non verificato.");
        log(ColdTrialPreparation.evidence(this));
        frequency = getIntent().getIntExtra("frequency", 0);
        try { DirectTrialPolicy.validateFrequency(frequency); }
        catch (Exception e) { setResult(RESULT_CANCELED); finish(); return; }
        priorBypass = getIntent().getBooleanExtra("priorBypass", false);
        audio = (AudioManager)getSystemService(AUDIO_SERVICE);
        LinearLayout panel = new LinearLayout(this); panel.setOrientation(1); panel.setPadding(24,16,24,16); panel.setBackgroundColor(0xff101924);
        TextView title = text("Prova ascolto FM dopo arresto", 24); panel.addView(title);
        panel.addView(text("Jancar deve restare in arresto forzato. Prova a cambiare frequenza e verifica ascoltando. Al termine Jancar non viene riavviata.", 16));
        value = text("", 34); panel.addView(value); updateFrequency();
        status = text("Preparazione driver…", 17); panel.addView(status);
        time = text("Durata massima: 20 secondi", 15); panel.addView(time);
        LinearLayout steps = new LinearLayout(this); panel.addView(steps);
        lower = new Button(this); lower.setText("− 0,1 MHz"); lower.setEnabled(false); steps.addView(lower, new LinearLayout.LayoutParams(0,-2,1));
        higher = new Button(this); higher.setText("+ 0,1 MHz"); higher.setEnabled(false); steps.addView(higher, new LinearLayout.LayoutParams(0,-2,1));
        lower.setOnClickListener(v -> tune(-1)); higher.setOnClickListener(v -> tune(1));
        LinearLayout response = new LinearLayout(this); panel.addView(response);
        heard = new Button(this); heard.setText("Sì, sento la radio e cambia"); heard.setEnabled(false); response.addView(heard, new LinearLayout.LayoutParams(0,-2,1));
        Button no = new Button(this); no.setText("Non si sente / termina"); response.addView(no, new LinearLayout.LayoutParams(0,-2,1));
        heard.setOnClickListener(v -> stopTrial(true, "L'utente conferma ascolto e cambio stazione"));
        no.setOnClickListener(v -> stopTrial(false, "Ascolto non confermato dall'utente"));
        ScrollView scroll = new ScrollView(this); scroll.addView(panel); setContentView(scroll);
        deadline = SystemClock.elapsedRealtime() + DirectTrialPolicy.TRIAL_MS;
        ui.post(tick);
        worker.execute(() -> {
            try {
                if (!ColdTrialPreparation.ready(this)) throw new IllegalStateException("Preparazione indipendente non valida");
                if (stopping.get()) return;
                log("Percorso: driver nativo ARM verificato + bypass Rockchip HDMIin_enable. Non e' il ramo CAMCORDER/proprieta di sistema.");
                driver = RockchipDriverLoader.load(this); log("Driver verificato e caricato nel processo privato");
                if (stopping.get()) return;
                opened = driver.openDev(); log("openDev=" + opened);
                if (!opened) throw new IllegalStateException("Apertura /dev/fm rifiutata dal driver");
                if (stopping.get()) return;
                powerAttempted = true;
                boolean up = driver.powerUp(frequency / 1000f); log("powerUp=" + up);
                if (!up) throw new IllegalStateException("Accensione FM rifiutata dal driver");
                if (stopping.get()) return;
                boolean tuned = driver.tune(frequency / 1000f); log("tune " + frequency + " kHz=" + tuned);
                if (!tuned) throw new IllegalStateException("Frequenza rifiutata dal driver");
                focusGranted = audio.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
                if (!focusGranted) throw new IllegalStateException("Focus audio non concesso");
                if (stopping.get()) return;
                TrialAudioRoute.apply(this, true); log("Richiesta bypass inviata (non prova dell'ascolto)");
                if (stopping.get()) return;
                log("setMute(false)=" + driver.setMute(false));
                ready = true;
                ui.post(() -> { if (!stopping.get()) { lower.setEnabled(true); higher.setEnabled(true); status.setText("Driver pronto. Cambia frequenza e verifica ascoltando."); } });
            } catch (Throwable failure) {
                log("Errore: " + failure.getClass().getSimpleName() + ": " + failure.getMessage());
                ui.post(() -> stopTrial(false, "Avvio diretto non riuscito"));
            }
        });
    }
    private TextView text(String content, int size) { TextView t = new TextView(this); t.setText(content); t.setTextSize(size); t.setTextColor(Color.WHITE); return t; }
    private void updateFrequency() { value.setText(String.format(Locale.ROOT,"%.1f MHz richiesti",frequency/1000.0)); }
    private final Runnable tick = new Runnable() {
        public void run() {
            if (stopping.get()) return;
            if (!ColdTrialPreparation.stopped(DirectFmTrialActivity.this)) { stopTrial(false,"PROVA INVALIDATA: Jancar non risulta piu in arresto forzato"); return; }
            long left = deadline - SystemClock.elapsedRealtime();
            if (left <= 0) { stopTrial(false, "Tempo terminato: ascolto non confermato"); return; }
            time.setText("Tempo rimasto: " + ((left + 999)/1000) + " secondi"); ui.postDelayed(this,250);
        }
    };
    private void tune(int direction) {
        if (!ready || stopping.get()) return;
        ready = false; lower.setEnabled(false); higher.setEnabled(false);
        final int target = PresetRules.step(frequency, direction);
        worker.execute(() -> {
            try {
                if (stopping.get()) return;
                boolean accepted = driver.tune(target/1000f); log("tune " + target + " kHz=" + accepted);
                if (!accepted) throw new IllegalStateException("Cambio frequenza non accettato");
                ui.post(() -> { if (!stopping.get()) { frequency=target; updateFrequency(); ready=true; lower.setEnabled(true); higher.setEnabled(true); heard.setEnabled(true); status.setText("Cambio accettato dal driver. Conferma solo se cambia anche l'ascolto."); } });
            } catch (Throwable failure) { log("Cambio: " + failure); ui.post(() -> stopTrial(false,"Cambio frequenza non riuscito")); }
        });
    }
    private synchronized void log(String line) { if (journal.length()<6000) journal.append(line).append('\n'); }
    private synchronized String report() { return journal.toString(); }
    private void stopTrial(boolean audible, String reason) {
        if (!stopping.compareAndSet(false,true)) return;
        ready=false; ui.removeCallbacks(tick); lower.setEnabled(false); higher.setEnabled(false); heard.setEnabled(false);
        status.setText("Chiusura della prova e ripristino…"); log(reason);
        // If a native call hangs, finish this activity and terminate only our private trial process.
        ui.postDelayed(() -> finishResult(false, "Scadenza ripristino: il processo di prova viene terminato"), 3000);
        worker.execute(() -> {
            try { TrialAudioRoute.apply(this, priorBypass); } catch (Throwable e) { log("Ripristino bypass: " + e); }
            try { if (driver != null && opened) driver.setMute(true); } catch (Throwable e) { log("Mute: " + e); }
            try { if (driver != null && powerAttempted) log("powerDown=" + driver.powerDown(0)); } catch (Throwable e) { log("Power-down: " + e); }
            try { if (driver != null && opened) log("closeDev=" + driver.closeDev()); } catch (Throwable e) { log("Chiusura: " + e); }
            try { if (focusGranted) audio.abandonAudioFocus(focus); } catch (Throwable ignored) { }
            worker.shutdown();
            ui.post(() -> finishResult(audible, reason));
        });
    }
    private boolean finished;
    private void finishResult(boolean audible, String reason) {
        if (finished) return; finished=true; log(reason);
        boolean valid = ColdTrialPreparation.ready(this);
        log(ColdTrialPreparation.evidence(this));
        if (!valid) log("PROVA INVALIDATA: Jancar non risulta piu arrestata");
        Intent result = new Intent().putExtra("audible", audible && valid).putExtra("report", report());
        setResult(RESULT_OK,result); finish();
        ui.postDelayed(() -> android.os.Process.killProcess(android.os.Process.myPid()),250);
    }
    @Override public void onBackPressed() { stopTrial(false,"Prova annullata"); }
    @Override protected void onPause() { super.onPause(); if (!finished && status != null) stopTrial(false,"Prova interrotta uscendo dalla schermata"); }
    @Override protected void onDestroy() { if (!finished && status != null) stopTrial(false,"Schermata terminata"); super.onDestroy(); }
}
