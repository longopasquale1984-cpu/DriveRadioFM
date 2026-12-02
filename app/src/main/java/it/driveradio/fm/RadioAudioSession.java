package it.driveradio.fm;

import android.content.*;
import android.os.*;
import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicBoolean;

/** App-context session. No Activity reference, boot entrypoint, or automatic reconnect. */
final class RadioAudioSession {
    interface Listener { void changed(String message, boolean busy, boolean releasable); }
    private static RadioAudioSession instance;
    static synchronized RadioAudioSession get(Context context) {
        if (instance == null) instance = new RadioAudioSession(context.getApplicationContext());
        return instance;
    }
    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean worker = new AtomicBoolean();
    private AtomicBoolean cancelled = new AtomicBoolean();
    private WeakReference<Listener> listener = new WeakReference<>(null);
    private ServiceConnection connection;
    private IBinder remote;
    private boolean bound, busy;
    private volatile boolean openAttempted;
    private String message = "Avvio autonomo non ancora provato. Il pulsante apre una sessione FM senza mostrare la radio originale.";
    private Runnable timeout;
    private final Binder callback = new Binder() {
        @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code == IBinder.INTERFACE_TRANSACTION) { if (reply != null) reply.writeString(AudioStartupContract.CALLBACK); return true; }
            if (code < 1 || code > 30) return super.onTransact(code, data, reply, flags);
            data.enforceInterface(AudioStartupContract.CALLBACK);
            // All verified callbacks return void. No callback dispatches any radio command.
            if (reply != null) reply.writeNoException();
            return true;
        }
    };
    private RadioAudioSession(Context context) { this.context = context; }
    boolean isBusy() { return busy; }
    boolean hasSession() { return bound || openAttempted; }
    void attach(Listener next) { listener = new WeakReference<>(next); publish(); }
    void detach(Listener previous) { if (listener.get() == previous) listener.clear(); }
    private void publish() { Listener current = listener.get(); if (current != null) current.changed(message, busy, hasSession()); }
    private void report(String text) { message = text; publish(); }
    void start(DexInspector info) {
        if (busy || hasSession()) { report("Prova già aperta o in corso. Usa Ferma prova prima di ripetere."); return; }
        try { AudioStartupContract.validate(info); }
        catch (Exception e) { report("Avvio non eseguito: " + e.getMessage()); return; }
        cancelled = new AtomicBoolean(); final AtomicBoolean token = cancelled;
        busy = true; report("Avvio del solo servizio radio Jancar…");
        connection = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName name, IBinder service) {
                if (token.get()) return;
                remote = service;
                if (!worker.compareAndSet(false, true)) return;
                new Thread(() -> {
                    String result;
                    try {
                        AudioStartupTransport.check(service);
                        if (token.get()) throw new IllegalStateException("Prova annullata");
                        openAttempted = true;
                        AudioStartupTransport.open(service, callback, context.getPackageName());
                        if (token.get()) throw new IllegalStateException("Tempo scaduto dopo open; usa Ferma prova");
                        AudioStartupTransport.enableAudio(service);
                        result = "open e unMute completati. SENZA aprire la radio originale: senti audio? Se sì, prova a cambiare frequenza. La risposta del servizio non verifica l’ascolto.";
                    } catch (Exception e) { result = "Avvio autonomo non riuscito: " + e.getClass().getSimpleName() + " — " + e.getMessage() + ". Usa Ferma prova prima del percorso originale."; }
                    finally { worker.set(false); }
                    final String done = result;
                    main.post(() -> { if (cancelled != token) return; if (timeout != null) main.removeCallbacks(timeout); busy = false; report(done); });
                }, "JancarAudioStartup").start();
            }
            @Override public void onServiceDisconnected(ComponentName name) {
                if (cancelled != token) return;
                token.set(true); remote = null; report("Servizio radio disconnesso. Nessun riavvio automatico; usa Ferma prova.");
            }
            @Override public void onNullBinding(ComponentName name) { if (cancelled != token) return; token.set(true); busy = false; releaseBinding(); report("Il servizio non offre IRadio. Avvio non eseguito."); }
            @Override public void onBindingDied(ComponentName name) { onServiceDisconnected(name); }
        };
        timeout = () -> {
            token.set(true);
            if (worker.get() || openAttempted) report("Tempo scaduto: chiamata Jancar ancora in corso. Nessun nuovo tentativo; attendi la risposta.");
            else { busy = false; releaseBinding(); report("Servizio non collegato entro il limite. Nessun tentativo automatico."); }
        };
        main.postDelayed(timeout, 14000);
        try {
            Intent request = new Intent().setComponent(new ComponentName("com.jancar.services", "com.jancar.services.radio.RadioService"));
            bound = context.bindService(request, connection, Context.BIND_AUTO_CREATE);
            if (!bound) { main.removeCallbacks(timeout); busy = false; releaseBinding(); report("Servizio Jancar non disponibile."); }
        } catch (Exception e) { main.removeCallbacks(timeout); busy = false; releaseBinding(); report("Collegamento non riuscito: " + e.getMessage()); }
    }
    void stop() {
        if (busy || worker.get()) { report("Attendi la conclusione della chiamata in corso prima di fermare la prova."); return; }
        cancelled.set(true);
        if (!openAttempted || remote == null) { openAttempted = false; releaseBinding(); report("Collegamento di prova rilasciato."); return; }
        final IBinder service = remote; busy = true; worker.set(true); report("Chiusura della sessione FM richiesta da te…");
        new Thread(() -> {
            String result;
            try { AudioStartupTransport.close(service); result = "Prova FM chiusa. Puoi usare la radio originale oppure ripetere l’avvio autonomo."; }
            catch (Exception e) { result = "Chiusura non confermata: " + e.getMessage() + ". Controlla la radio originale."; }
            finally { worker.set(false); }
            final String done = result;
            main.post(() -> { busy = false; openAttempted = false; releaseBinding(); report(done); });
        }, "JancarAudioStop").start();
    }
    private void releaseBinding() {
        if (timeout != null) main.removeCallbacks(timeout);
        if (connection != null) try { context.unbindService(connection); } catch (IllegalArgumentException ignored) { }
        connection = null; bound = false; remote = null;
    }
}
