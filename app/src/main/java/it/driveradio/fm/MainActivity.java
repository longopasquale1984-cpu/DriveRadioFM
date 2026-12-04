package it.driveradio.fm;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Typeface;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Experimental direct tuning after firmware metadata and live-unit validation. */
public class MainActivity extends Activity {
    private static final int PAGE_LINES = 13, MAX_DEX_BYTES = 24 * 1024 * 1024;
    private static final int EXPORT_DOCUMENT = 140;
    private Button exportFiles;
    private boolean exporting;
    private TextView output, counter;
    private Button analyze, readFrequency, tuneFrequency, audioDiagnosis;
    private TextView frequencyValue, frequencySyncStatus;
    private final java.util.concurrent.atomic.AtomicBoolean monitorWorkerActive = new java.util.concurrent.atomic.AtomicBoolean();
    private boolean monitorMetadataReady, monitorBound;
    private IBinder monitorBinder;
    private ServiceConnection monitorConnection;
    private int monitorGeneration;
    private long monitorBindAt;
    private final Runnable monitorTick = new Runnable() {
        @Override public void run() {
            if (!resumed || exiting || isDestroyed() || isFinishing()) return;
            if (!running && !exporting && !liveBusy && !assisted.pending && !liveWorkerActive.get()) {
                if (!monitorMetadataReady) readLiveFrequency();
                else if (monitorBinder != null) refreshDisplayedFrequency();
                else if (!monitorBound) connectFrequencyMonitor();
                else if (SystemClock.elapsedRealtime() - monitorBindAt > 4000) {
                    stopFrequencyMonitorConnection(); monitorMetadataReady = false;
                    frequencySyncStatus.setText("Sincronizzazione in attesa del servizio radio");
                }
            }
            liveHandler.postDelayed(this, monitorMetadataReady ? 1000 : 4000);
        }
    };
    private Integer lastReadKhz;
    private java.util.concurrent.atomic.AtomicBoolean activeCancellation;
    private TextView liveStatus;
    private volatile DexInspector lastInspection;
    private final Handler liveHandler = new Handler(Looper.getMainLooper());
    private final java.util.concurrent.atomic.AtomicBoolean liveWorkerActive = new java.util.concurrent.atomic.AtomicBoolean();
    private ServiceConnection liveConnection;
    private boolean liveBound, liveBusy;
    private int liveGeneration;
    private Runnable liveTimeout;
    private ArrayList<String> pages = new ArrayList<>();
    private int page;
    private volatile boolean running;
    private Updater updater;
    private boolean awaitingOriginalReturn;
    private final AssistedStartState assisted = new AssistedStartState();
    private boolean resumed, exiting;
    private Runnable returnToDriveRadio;
    private Runnable automaticStart;
    private Button activateFm;
    private static final String RETURN_FROM_RADIO = "it.driveradio.fm.return";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        updater = new Updater(this);
        getWindow().setStatusBarColor(0xff101924);
        getWindow().setNavigationBarColor(0xff101924);
        LinearLayout screen = new LinearLayout(this); screen.setOrientation(1);
        screen.setPadding(20, 12, 20, 12); screen.setBackgroundColor(0xff101924); setContentView(screen);
        TextView title = label("DriveRadio FM 0.16 — Frequenza sincronizzata", 24); screen.addView(title);
        LinearLayout shortcuts = new LinearLayout(this); screen.addView(shortcuts);
        activateFm = new Button(this); activateFm.setText("Riavvia FM assistito"); shortcuts.addView(activateFm, new LinearLayout.LayoutParams(0, -2, 1));
        activateFm.setOnClickListener(v -> activateOriginalRadio());
        Button exitFm = new Button(this); exitFm.setText("Esci e ferma FM"); shortcuts.addView(exitFm, new LinearLayout.LayoutParams(0, -2, 1));
        exitFm.setOnClickListener(v -> exitAndStopFm());
        exportFiles = new Button(this); exportFiles.setText("Esporta file Jancar"); screen.addView(exportFiles);
        exportFiles.setOnClickListener(v -> {
            if (running || liveBusy || exporting) { Toast.makeText(this, "Attendi la fine dell’operazione", Toast.LENGTH_SHORT).show(); return; }
            Intent save = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip").addCategory(Intent.CATEGORY_OPENABLE);
            save.putExtra(Intent.EXTRA_TITLE, "DriveRadio-Jancar.zip");
            try { startActivityForResult(save, EXPORT_DOCUMENT); }
            catch (ActivityNotFoundException e) { Toast.makeText(this, "Selettore di salvataggio non disponibile", Toast.LENGTH_LONG).show(); }
        });
        LinearLayout root = new LinearLayout(this); root.setOrientation(1);
        ScrollView mainScroll = new ScrollView(this); mainScroll.setFillViewport(true); mainScroll.addView(root);
        screen.addView(mainScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView notice = label("Avvio assistito: la radio originale appare per circa 4 secondi, poi ritorna DriveRadio. Home lascia l’ascolto attivo; Esci e ferma FM invia lo spegnimento FM.", 15);
        root.addView(notice);
        root.addView(label("Valore restituito dal servizio", 14));
        frequencyValue = label("— MHz", 42); root.addView(frequencyValue);
        frequencySyncStatus = label("In attesa della frequenza radio", 14); root.addView(frequencySyncStatus);
        LinearLayout radioButtons = new LinearLayout(this);
        readFrequency = new Button(this); readFrequency.setText("Leggi valore radio"); radioButtons.addView(readFrequency, new LinearLayout.LayoutParams(0, -2, 1));
        tuneFrequency = new Button(this); tuneFrequency.setText("Cambia frequenza (prova)"); radioButtons.addView(tuneFrequency, new LinearLayout.LayoutParams(0, -2, 1)); root.addView(radioButtons);
        tuneFrequency.setOnClickListener(v -> showTuneDialog());
        readFrequency.setOnClickListener(v -> readLiveFrequency());
        liveStatus = label("Preparazione FM. La sintonia usa il percorso già verificato. Il ritorno a questa schermata non conferma da solo la presenza dell’audio.", 16);
        root.addView(liveStatus);
        audioDiagnosis = new Button(this); audioDiagnosis.setText("Leggi dettagli sorgente FM (solo file)"); root.addView(audioDiagnosis);
        audioDiagnosis.setOnClickListener(v -> inspectStartup());
        analyze = new Button(this); analyze.setText("Leggi interfaccia audio"); root.addView(analyze);
        analyze.setOnClickListener(v -> inspect());
        LinearLayout navigation = new LinearLayout(this);
        Button previous = new Button(this); previous.setText("◀ Prima");
        counter = label("", 17); counter.setGravity(Gravity.CENTER);
        Button next = new Button(this); next.setText("Dopo ▶");
        navigation.addView(previous, new LinearLayout.LayoutParams(0, -2, 1));
        navigation.addView(counter, new LinearLayout.LayoutParams(0, -1, 1));
        navigation.addView(next, new LinearLayout.LayoutParams(0, -2, 1)); root.addView(navigation);
        previous.setOnClickListener(v -> { if (page > 0) { page--; render(); } });
        next.setOnClickListener(v -> { if (page + 1 < pages.size()) { page++; render(); } });
        ScrollView scroll = new ScrollView(this); output = label("", 17); output.setTypeface(Typeface.MONOSPACE);
        output.setTextIsSelectable(true); scroll.addView(output);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 380));
        LinearLayout bottom = new LinearLayout(this);
        Button copy = new Button(this); copy.setText("Copia risultato"); bottom.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        copy.setOnClickListener(v -> {
            StringBuilder all = new StringBuilder(); for (String p : pages) all.append(p).append("\n\n");
            ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("DriveRadio diagnosi", all.toString()));
            Toast.makeText(this, "Risultato copiato", Toast.LENGTH_SHORT).show();
        });
        Button fullReport = new Button(this); fullReport.setText("Dettagli completi"); bottom.addView(fullReport, new LinearLayout.LayoutParams(0, -2, 1));
        fullReport.setOnClickListener(v -> {
            if (running || liveBusy) return;
            try {
                ArrayList<String> loaded = new ArrayList<>();
                StringBuilder chunk = new StringBuilder(); int rows = 0;
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(new File(getFilesDir(), "audio-route-report-0.16.txt")), "UTF-8"))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        chunk.append(line).append('\n');
                        if (++rows == PAGE_LINES) { loaded.add(chunk.toString()); chunk.setLength(0); rows = 0; }
                    }
                }
                if (chunk.length() > 0) loaded.add(chunk.toString());
                if (!loaded.isEmpty()) { pages = loaded; page = 0; render(); }
            } catch (IOException e) { Toast.makeText(this, "Prima premi Leggi dettagli sorgente FM", Toast.LENGTH_LONG).show(); }
        });
        Button update = new Button(this); update.setText("Aggiornamenti"); shortcuts.addView(update, new LinearLayout.LayoutParams(0, -2, 1));
        update.setOnClickListener(v -> new AlertDialog.Builder(this).setItems(new String[]{"Controlla aggiornamenti", "Installa APK scaricato"}, (d, which) -> {
            if (which == 0) updater.check(true); else updater.install();
        }).show()); root.addView(bottom);
        if (state != null) awaitingOriginalReturn = state.getBoolean("awaitingOriginalReturn", false);
        if (state != null && state.getStringArrayList("pages") != null) { pages = state.getStringArrayList("pages"); page = state.getInt("page", 0); }
        if (pages.isEmpty()) pages.add("DriveRadio FM: avvio assistito.\n\nLa radio originale si apre brevemente per inizializzare l’audio. DriveRadio torna poi in primo piano.\n\nCambia frequenza usa il percorso già verificato.\nHome lascia la radio accesa.\nEsci e ferma FM (o Indietro) invia lo spegnimento FM e torna alla Home.\n\nLa presenza dell’audio va verificata ascoltando.");
        render();
        if (state != null) {
            assisted.pending = state.getBoolean("assisted.pending", false);
            assisted.claimed = state.getBoolean("assisted.claimed", false);
            assisted.dueAt = state.getLong("assisted.dueAt", 0);
            if (assisted.pending && !assisted.claimed) scheduleAssistedReturn();
        } else if (!getIntent().getBooleanExtra(RETURN_FROM_RADIO, false)) {
            automaticStart = () -> { if (resumed && !exiting && !isFinishing()) activateOriginalRadio(); };
            liveHandler.postDelayed(automaticStart, 350);
        }
    }
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != EXPORT_DOCUMENT || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        final android.net.Uri destination = data.getData();
        exporting = true; exportFiles.setEnabled(false); exportFiles.setText("Copia file Jancar in corso…");
        new Thread(() -> {
            String failure = null;
            try {
                List<JancarExport.Source> files = new ArrayList<>(); Set<String> seen = new HashSet<>();
                StringBuilder report = new StringBuilder("DriveRadio 0.16 - copia dei file installati. Nessun dato personale delle app incluso.\n");
                int library = 0;
                for (String pkg : new String[]{"com.jancar.radio", "com.jancar.services"}) {
                    PackageInfo info = getPackageManager().getPackageInfo(pkg, PackageManager.GET_SHARED_LIBRARY_FILES);
                    ApplicationInfo app = info.applicationInfo;
                    report.append(pkg).append(" version=").append(info.versionName).append(" code=").append(info.versionCode).append('\n');
                    if (app.sourceDir == null) throw new IOException("APK principale non individuato: " + pkg);
                    addExportFile(files, seen, pkg + "/base.apk", app.sourceDir);
                    if (app.splitSourceDirs != null) for (int i = 0; i < app.splitSourceDirs.length; i++)
                        addExportFile(files, seen, pkg + "/split-" + i + ".apk", app.splitSourceDirs[i]);
                    if (app.sharedLibraryFiles != null) for (String path : app.sharedLibraryFiles) {
                        if (path == null || !(path.endsWith(".apk") || path.endsWith(".jar"))) continue;
                        String name = new File(path).getName().replaceAll("[^a-zA-Z0-9_.-]", "_");
                        addExportFile(files, seen, "shared/" + (++library) + "-" + name, path);
                    }
                }
                OutputStream stream = getContentResolver().openOutputStream(destination, "w");
                if (stream == null) throw new IOException("Cartella non scrivibile");
                JancarExport.write(stream, files, report.toString());
            } catch (Exception e) {
                failure = e.getClass().getSimpleName() + ": " + e.getMessage();
                try { android.provider.DocumentsContract.deleteDocument(getContentResolver(), destination); } catch (Exception ignored) { }
            }
            final String error = failure;
            runOnUiThread(() -> {
                exporting = false;
                if (isDestroyed() || isFinishing()) return;
                exportFiles.setEnabled(true); exportFiles.setText("Esporta file Jancar");
                if (error != null) { new AlertDialog.Builder(this).setTitle("Esportazione non riuscita").setMessage(error).setPositiveButton("OK", null).show(); return; }
                new AlertDialog.Builder(this).setTitle("File Jancar esportati")
                    .setMessage("Archivio ZIP salvato nella posizione scelta. Contiene le copie degli APK Radio e Jancar Services e delle librerie condivise dichiarate. Ora puoi condividerlo con il telefono.")
                    .setNegativeButton("Chiudi", null).setPositiveButton("Condividi", (d, w) -> {
                        Intent share = new Intent(Intent.ACTION_SEND).setType("application/zip");
                        share.putExtra(Intent.EXTRA_STREAM, destination); share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        share.setClipData(ClipData.newRawUri("File Jancar", destination));
                        try { startActivity(Intent.createChooser(share, "Invia DriveRadio-Jancar.zip")); }
                        catch (ActivityNotFoundException e) { Toast.makeText(this, "Apri la cartella scelta dal File Manager", Toast.LENGTH_LONG).show(); }
                    }).show();
            });
        }, "JancarApkExport").start();
    }
    private void addExportFile(List<JancarExport.Source> files, Set<String> seen, String name, String path) throws IOException {
        File file = new File(path); String canonical = file.getCanonicalPath();
        if (!seen.add(canonical)) return;
        if (!file.isFile() || !file.canRead()) throw new IOException("File non leggibile: " + file.getName());
        files.add(new JancarExport.Source(name, file));
    }
    private void activateOriginalRadio() {
        if (liveBusy || running || exporting || liveWorkerActive.get() || assisted.pending || exiting) {
            Toast.makeText(this, "Attendi la fine dell’operazione in corso", Toast.LENGTH_LONG).show(); return;
        }
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(OriginalFmRequest.PACKAGE);
            if (launch == null) throw new IllegalStateException("App radio originale non trovata");
            // Launch the genuine installed activity; never spoof a headless start or load its classes.
            if (!assisted.begin(SystemClock.elapsedRealtime())) return;
            awaitingOriginalReturn = true;
            activateFm.setEnabled(false);
            liveStatus.setText("Avvio radio originale. Ritorno automatico a DriveRadio tra circa 4 secondi…");
            startActivity(launch);
            scheduleAssistedReturn();
        } catch (Exception e) {
            assisted.cancel(); awaitingOriginalReturn = false; activateFm.setEnabled(true);
            liveStatus.setText("Avvio FM non riuscito: " + e.getMessage());
        }
    }
    private void scheduleAssistedReturn() {
        if (returnToDriveRadio != null) liveHandler.removeCallbacks(returnToDriveRadio);
        returnToDriveRadio = () -> {
            if (exiting || isDestroyed() || isFinishing() || !assisted.claimReturn(SystemClock.elapsedRealtime())) return;
            KeyguardManager keyguard = (KeyguardManager)getSystemService(KEYGUARD_SERVICE);
            if (keyguard != null && keyguard.isKeyguardLocked()) { assisted.cancel(); return; }
            try {
                ActivityManager manager = (ActivityManager)getSystemService(ACTIVITY_SERVICE);
                for (ActivityManager.AppTask task : manager.getAppTasks()) {
                    ActivityManager.RecentTaskInfo info = task.getTaskInfo();
                    if (info != null && info.id == getTaskId()) { task.moveToFront(); return; }
                }
                Intent back = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                back.putExtra(RETURN_FROM_RADIO, true); startActivity(back);
            } catch (Exception e) {
                assisted.cancel();
                liveStatus.setText("Ritorno automatico non riuscito. Premi HOME e riapri DriveRadio: " + e.getMessage());
                activateFm.setEnabled(true);
            }
        };
        liveHandler.postDelayed(returnToDriveRadio, Math.max(0, assisted.dueAt - SystemClock.elapsedRealtime()));
    }
    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); setIntent(intent); }
    @Override protected void onResume() {
        super.onResume(); resumed = true;
        monitorMetadataReady = false;
        liveHandler.removeCallbacks(monitorTick);
        // Delay the first read so the existing 350ms assisted launch is never blocked by monitoring.
        liveHandler.postDelayed(monitorTick, 1000);
        if (awaitingOriginalReturn && liveStatus != null) {
            awaitingOriginalReturn = false; assisted.cancel();
            if (returnToDriveRadio != null) liveHandler.removeCallbacks(returnToDriveRadio);
            activateFm.setEnabled(true);
            liveStatus.setText("DriveRadio pronta. Verifica che si senta la radio e prova a cambiare frequenza. Home mantiene l’ascolto; Esci e ferma FM lo interrompe.");

        }
    }
    @Override protected void onPause() {
        resumed = false; liveHandler.removeCallbacks(monitorTick); stopFrequencyMonitorConnection();
        if (frequencySyncStatus != null) frequencySyncStatus.setText("Sincronizzazione sospesa fuori da DriveRadio");
        super.onPause();
    }
    private boolean applyRadioValues(int[] values) {
        boolean valid = values != null && values[1] == 1 && values[0] >= 87500 && values[0] <= 108000;
        if (valid) {
            lastReadKhz = values[0];
            String displayed = String.format(Locale.ROOT, "%.2f MHz", values[0] / 1000.0);
            if (!displayed.contentEquals(frequencyValue.getText())) frequencyValue.setText(displayed);
            frequencySyncStatus.setText("Aggiornamento automatico della frequenza attivo");
        } else {
            lastReadKhz = null; frequencyValue.setText("— MHz");
            frequencySyncStatus.setText("Frequenza FM non disponibile");
        }
        return valid;
    }
    private void markMonitorReady() {
        monitorMetadataReady = true;
        if (resumed && !exiting) {
            liveHandler.removeCallbacks(monitorTick); liveHandler.postDelayed(monitorTick, 1000);
        }
    }
    private void connectFrequencyMonitor() {
        if (!resumed || exiting || monitorConnection != null) return;
        final int generation = ++monitorGeneration;
        monitorConnection = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName name, IBinder service) {
                if (generation != monitorGeneration || !resumed || exiting) return;
                monitorBinder = service; refreshDisplayedFrequency();
            }
            @Override public void onServiceDisconnected(ComponentName name) { lost(); }
            @Override public void onNullBinding(ComponentName name) { lost(); }
            @Override public void onBindingDied(ComponentName name) { lost(); }
            private void lost() {
                if (generation != monitorGeneration) return;
                stopFrequencyMonitorConnection(); monitorMetadataReady = false;
                frequencySyncStatus.setText("Sincronizzazione in attesa del servizio radio");
            }
        };
        try {
            Intent request = new Intent().setComponent(new ComponentName("com.jancar.services", "com.jancar.services.radio.RadioService"));
            monitorBindAt = SystemClock.elapsedRealtime();
            monitorBound = bindService(request, monitorConnection, 0);
            if (!monitorBound) {
                stopFrequencyMonitorConnection(); monitorMetadataReady = false;
                frequencySyncStatus.setText("Servizio radio non disponibile per la sincronizzazione");
            }
        } catch (Exception e) {
            stopFrequencyMonitorConnection(); monitorMetadataReady = false;
            frequencySyncStatus.setText("Sincronizzazione non disponibile: " + e.getMessage());
        }
    }
    private void refreshDisplayedFrequency() {
        if (!resumed || exiting || running || exporting || liveBusy || assisted.pending || monitorBinder == null) return;
        if (!monitorWorkerActive.compareAndSet(false, true)) return;
        final IBinder service = monitorBinder;
        final int generation = monitorGeneration, manualGeneration = liveGeneration;
        new Thread(() -> {
            int[] read = null;
            try { read = RadioFrequencyReader.read(service); }
            catch (Exception ignored) { }
            final int[] values = read;
            runOnUiThread(() -> {
                try {
                if (!resumed || exiting || isDestroyed() || isFinishing() || generation != monitorGeneration
                    || manualGeneration != liveGeneration || liveBusy || running || exporting) return;
                if (values != null) applyRadioValues(values);
                else {
                    frequencySyncStatus.setText("Ultima frequenza letta: sincronizzazione temporaneamente non disponibile");
                    stopFrequencyMonitorConnection(); monitorMetadataReady = false;
                }
                } finally { monitorWorkerActive.set(false); }
            });
        }, "JancarFrequencyMonitor").start();
    }
    private void stopFrequencyMonitorConnection() {
        ++monitorGeneration; monitorBinder = null;
        if (monitorConnection != null) {
            try { unbindService(monitorConnection); } catch (IllegalArgumentException ignored) { }
        }
        monitorConnection = null; monitorBound = false;
    }
    private ComponentName sendOriginalCommand(Intent command) throws Exception {
        ComponentName target = new ComponentName(OriginalFmRequest.PACKAGE, OriginalFmRequest.SERVICE);
        if (!target.equals(command.getComponent())) throw new IllegalArgumentException("Destinazione FM non valida");
        boolean stop = OriginalFmRequest.ACTION_STOP.equals(command.getAction());
        if (!stop && (command.getAction() != null || !command.hasExtra(OriginalFmRequest.EXTRA_FREQUENCY)))
            throw new IllegalArgumentException("Richiesta FM non valida");
        if (!stop) {
            Bundle extras = command.getExtras();
            int units = command.getIntExtra(OriginalFmRequest.EXTRA_FREQUENCY, -1);
            if (extras == null || extras.size() != 1 || units < 8750 || units > 10800 || units % 10 != 0)
                throw new IllegalArgumentException("Parametri sintonia FM non validi");
        }
        if (stop && command.getExtras() != null && !command.getExtras().isEmpty())
            throw new IllegalArgumentException("Stop FM con parametri inattesi");
        ServiceInfo service = getPackageManager().getServiceInfo(target, 0);
        if (!service.enabled || !service.exported || !service.applicationInfo.enabled)
            throw new IllegalStateException("Servizio FM originale non accessibile");
        return startService(command);
    }
    private void exitAndStopFm() {
        if (exiting) return;
        liveHandler.removeCallbacks(monitorTick); stopFrequencyMonitorConnection();
        if (automaticStart != null) liveHandler.removeCallbacks(automaticStart);
        if (returnToDriveRadio != null) liveHandler.removeCallbacks(returnToDriveRadio);
        assisted.cancel(); awaitingOriginalReturn = false;
        if (liveBusy || liveConnection != null) finishLive("Uscita in corso…");
        try {
            Intent stop = new Intent(OriginalFmRequest.ACTION_STOP).setComponent(new ComponentName(OriginalFmRequest.PACKAGE, OriginalFmRequest.SERVICE));
            if (sendOriginalCommand(stop) == null) throw new IllegalStateException("Servizio FM non disponibile");
            exiting = true;
            // Show HOME before removing our task, so the retained OEM activity cannot regain focus and restart FM.
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(home);
            finishAndRemoveTask();
        } catch (Exception e) {
            exiting = false;
            if (resumed) { liveHandler.removeCallbacks(monitorTick); liveHandler.postDelayed(monitorTick, 1000); }
            new AlertDialog.Builder(this).setTitle("Arresto FM non confermato")
                .setMessage("La richiesta non è riuscita: " + e.getMessage() + ". Puoi riprovare o chiudere solo DriveRadio; la radio potrebbe continuare a suonare.")
                .setNegativeButton("Resta qui", null).setPositiveButton("Chiudi solo DriveRadio", (d, w) -> { exiting = true; finishAndRemoveTask(); }).show();
        }
    }
    @Override public void onBackPressed() { exitAndStopFm(); }
    @Override protected void onDestroy() {
        liveHandler.removeCallbacks(monitorTick); stopFrequencyMonitorConnection();
        if (automaticStart != null) liveHandler.removeCallbacks(automaticStart);
        if (returnToDriveRadio != null) liveHandler.removeCallbacks(returnToDriveRadio);
        super.onDestroy();
    }
    private void inspectStartup() {
        if (running || liveBusy || liveWorkerActive.get()) return;
        running = true; audioDiagnosis.setEnabled(false); analyze.setEnabled(false); readFrequency.setEnabled(false); tuneFrequency.setEnabled(false);
        liveStatus.setText("Analisi dei file radio e SDK: nessun comando al servizio…");
        new Thread(() -> {
            ArrayList<String> result;
            try { result = collect(true); }
            catch (Exception e) { result = new ArrayList<>(); result.add("Diagnosi non riuscita: " + e.getMessage()); }
            final ArrayList<String> done = result;
            runOnUiThread(() -> {
                running = false;
                if (isDestroyed() || isFinishing()) return;
                pages = done; page = 0; render();
                audioDiagnosis.setEnabled(true); analyze.setEnabled(true); readFrequency.setEnabled(true); tuneFrequency.setEnabled(true);
                liveStatus.setText("Report avvio pronto: " + pages.size() + " pagine. Dati statici, nessuna correzione audio applicata.");
                if (output.getParent() instanceof ScrollView && output.getParent().getParent() instanceof View) ((View)output.getParent()).requestFocus();
            });
        }, "JancarStartupFileTrace").start();
    }
    private TextView label(String value, int size) {
        TextView view = new TextView(this); view.setText(value); view.setTextSize(size); view.setTextColor(0xffedf5ff);
        view.setPadding(4, 4, 4, 4); return view;
    }
    private void render() {
        if (page >= pages.size()) page = 0;
        counter.setText((page + 1) + " / " + pages.size()); output.setText(pages.get(page));
        if (output.getParent() instanceof ScrollView) ((ScrollView)output.getParent()).scrollTo(0, 0);
    }
    private void inspect() {
        if (running || liveBusy) return;
        running = true; analyze.setEnabled(false); readFrequency.setEnabled(false); tuneFrequency.setEnabled(false); analyze.setText("Lettura file in corso…");
        new Thread(() -> {
            ArrayList<String> result;
            try { result = collect(); }
            catch (Exception e) { result = new ArrayList<>(); result.add("Lettura non riuscita: " + e.getClass().getSimpleName() + "\n" + e.getMessage()); }
            final ArrayList<String> finished = result;
            runOnUiThread(() -> {
                running = false;
                if (isFinishing() || isDestroyed()) return;
                pages = finished; page = 0; render(); analyze.setEnabled(true); readFrequency.setEnabled(true); tuneFrequency.setEnabled(true); analyze.setText("Ripeti lettura interfaccia audio");
            });
        }, "JancarFileInspector").start();
    }
    private ArrayList<String> collect() throws Exception { return collect(false); }
    private ArrayList<String> collect(boolean startup) throws Exception {
        String launcherClass = null;
        if (startup) {
            Intent launch = getPackageManager().getLaunchIntentForPackage("com.jancar.radio");
            if (launch != null && launch.getComponent() != null) launcherClass = launch.getComponent().getClassName();
        }
        DexInspector info = new DexInspector(startup, launcherClass); ArrayList<String> details = new ArrayList<>();
        ArrayList<String> packageSummary = new ArrayList<>(); Set<String> sources = new LinkedHashSet<>();
        PackageManager pm = getPackageManager();
        for (String name : new String[]{startup ? "com.jancar.radio" : "com.jancar.services", startup ? "com.jancar.services" : "com.jancar.radio"}) {
            try {
                PackageInfo pkg = pm.getPackageInfo(name, PackageManager.GET_SERVICES | PackageManager.GET_SHARED_LIBRARY_FILES);
                packageSummary.add(name + " v" + pkg.versionName + " (" + pkg.versionCode + ")");
                ApplicationInfo app = pkg.applicationInfo;
                if (app.sourceDir != null) sources.add(app.sourceDir);
                if (app.splitSourceDirs != null) sources.addAll(Arrays.asList(app.splitSourceDirs));
                if (app.sharedLibraryFiles != null) sources.addAll(Arrays.asList(app.sharedLibraryFiles));
                if (pkg.services != null) for (ServiceInfo service : pkg.services) if (service.name.toLowerCase(Locale.ROOT).contains("radio") || service.name.endsWith("FmService")) {
                    details.add("SERVIZIO " + service.name); details.add("exported=" + service.exported + " perm=" + service.permission);
                }
            } catch (PackageManager.NameNotFoundException e) { packageSummary.add(name + ": non trovato"); }
        }
        long total = 0; int archives = 0;
        for (String source : sources) {
            if (++archives > 16 || total >= 64L * 1024 * 1024) { details.add("Limite di lettura raggiunto"); break; }
            try (ZipFile zip = new ZipFile(source)) {
                int dexCount = 0;
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    if (!entry.getName().matches("classes([0-9]+)?\\.dex")) continue;
                    if (++dexCount > 16) { details.add("Troppi DEX: " + new File(source).getName()); break; }
                    if (entry.getSize() > MAX_DEX_BYTES || total + Math.max(0, entry.getSize()) > 64L * 1024 * 1024) { details.add("DEX oltre limite: " + entry.getName()); continue; }
                    ByteArrayOutputStream data = new ByteArrayOutputStream();
                    try (InputStream input = zip.getInputStream(entry)) {
                        byte[] buffer = new byte[8192]; int n;
                        while ((n = input.read(buffer)) != -1) {
                            total += n;
                            if (data.size() + n > MAX_DEX_BYTES || total > 64L * 1024 * 1024) throw new IOException("Limite dimensione DEX");
                            data.write(buffer, 0, n);
                        }
                    }
                    int before = info.methods.size(); info.read(data.toByteArray());
                    if (info.methods.size() > before) details.add("Interfaccia in " + new File(source).getName() + "/" + entry.getName());
                }
            } catch (Exception e) { details.add("Non letto " + new File(source).getName() + ": " + e.getClass().getSimpleName()); }
        }
        ArrayList<String> lines = new ArrayList<>();
        if (!startup) {
        lines.add("DRIVERADIO 0.16 / METADATI DA FILE");
        lines.add("Android SDK " + Build.VERSION.SDK_INT + " · " + Build.HARDWARE);
        lines.addAll(packageSummary);
        lines.add("Interfacce trovate: " + info.methods.size());
        if (info.methods.isEmpty()) lines.add("Interfaccia non trovata/leggibile");
        else lines.add("Codici letti dai file, non testati");
        for (String method : new String[]{"open", "close", "unMute", "mute", "getFreq", "setFreq", "getBand"}) {
            String number = null;
            for (Map.Entry<String, String> entry : info.transactions.entrySet()) {
                if (entry.getKey().endsWith("/IRadio$Stub;#" + method)) { number = entry.getValue(); break; }
            }
            lines.add(method + " = " + (number == null ? "non trovato" : number));
        }
        for (Map.Entry<String, String> entry : info.descriptors.entrySet()) { lines.add("DESCRIPTOR " + entry.getKey()); lines.add(entry.getValue()); }
        lines.addAll(details);
        for (Map.Entry<String, List<String>> entry : info.methods.entrySet()) {
            lines.add("CLASSE " + entry.getKey()); lines.addAll(entry.getValue());
        }
        for (Map.Entry<String, String> entry : info.transactions.entrySet()) lines.add(entry.getKey() + " = " + entry.getValue());
        }
        if (startup) {
            lines = new ArrayList<>();
            lines.add("DriveRadio 0.16 · SDK " + Build.VERSION.SDK_INT);
            lines.addAll(packageSummary);
            lines.addAll(AudioRouteReport.summarize(info));
            try {
                File saved = new File(getFilesDir(), "audio-route-report-0.16.txt");
                try (Writer writer = new OutputStreamWriter(new FileOutputStream(saved), "UTF-8")) {
                    writer.write("DriveRadio 0.16 - dettagli sorgente FM\n");
                    for (String line : packageSummary) writer.write(line + "\n");
                    for (String line : AudioRouteReport.full(info)) writer.write(line + "\n");
                }
            } catch (IOException ignored) { }
        }
        ArrayList<String> result = new ArrayList<>();
        for (int first = 0; first < lines.size(); first += PAGE_LINES) {
            StringBuilder text = new StringBuilder();
            for (int i = first; i < Math.min(first + PAGE_LINES, lines.size()); i++) text.append(lines.get(i)).append('\n');
            result.add(text.toString());
        }
        lastInspection = info;
        return result;
    }
    private void showTuneDialog() {
        if (running || liveBusy) return;
        EditText input = new EditText(this); input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setHint("Esempio: 105.3 MHz");
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(8)});
        if (lastReadKhz != null) input.setText(FmFrequency.format(lastReadKhz / 10));
        LinearLayout body = new LinearLayout(this); body.setOrientation(1); body.setPadding(24, 8, 24, 8);
        TextView instruction = new TextView(this); instruction.setText("Scegli una frequenza diversa da quella attuale. La prova chiede alla radio originale di cambiare stazione, poi rilegge il valore. La verifica decisiva è ascoltare se cambia davvero.");
        body.addView(instruction); body.addView(input);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Prova di sintonia FM").setView(body)
            .setPositiveButton("Sintonizza", null).setNegativeButton("Annulla", null).create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w -> {
            try {
                int target = FmFrequency.parse(input.getText().toString()) * 10;
                dialog.dismiss(); requestFrequency(target);
            } catch (RuntimeException e) { input.setError("Inserisci 87.5–108.0 MHz, a passi di 0.1."); }
        })); dialog.show();
    }
    private void readLiveFrequency() { requestFrequency(null); }
    private void requestFrequency(final Integer targetKhz) {
        if (running || liveBusy) return;
        if (liveWorkerActive.get()) {
            liveStatus.setText("La precedente chiamata al servizio non è ancora terminata. Nessuna nuova richiesta inviata."); return;
        }
        liveBusy = true; analyze.setEnabled(false); readFrequency.setEnabled(false); tuneFrequency.setEnabled(false);
        final int generation = ++liveGeneration;
        final java.util.concurrent.atomic.AtomicBoolean cancelled = new java.util.concurrent.atomic.AtomicBoolean();
        activeCancellation = cancelled;
        liveStatus.setText("Verifica interfaccia nei file Jancar…");
        liveTimeout = () -> {
            if (generation == liveGeneration) finishLive("Tempo scaduto. Nessuna ripetizione automatica. Se hai richiesto la sintonia, verifica la stazione sulla radio originale.");
        };
        liveHandler.postDelayed(liveTimeout, 12000);
        new Thread(() -> {
            try {
                collect();
                DexInspector info = lastInspection;
                RadioReadPolicy.validate(info.descriptors, info.transactions, info.methods);
                runOnUiThread(() -> { if (generation == liveGeneration && !isDestroyed()) connectForReading(generation, targetKhz, cancelled); });
            } catch (Exception e) {
                runOnUiThread(() -> { if (generation == liveGeneration && !isDestroyed()) finishLive("Lettura non eseguita: " + e.getMessage()); });
            }
        }, "JancarReadValidation").start();
    }
    private void connectForReading(final int generation, final Integer targetKhz, final java.util.concurrent.atomic.AtomicBoolean cancelled) {
        liveStatus.setText("Collegamento al servizio radio già attivo…");
        liveConnection = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName name, IBinder binder) {
                if (generation != liveGeneration) return;
                if (!liveWorkerActive.compareAndSet(false, true)) { finishLive("Una lettura è ancora in corso."); return; }
                liveStatus.setText(targetKhz == null ? "Lettura getFreq e getBand…" : "Prova di sintonia e rilettura…");
                new Thread(() -> {
                    String result;
                    int[] readValues = null;
                    try {
                        if (cancelled.get()) throw new IllegalStateException("Operazione annullata");
                        if (targetKhz != null) {
                            int[] before = RadioFrequencyReader.read(binder);
                            int units = OriginalFmRequest.frequencyUnits(targetKhz, before[0], before[1]);
                            runOnUiThread(() -> sendOriginalFm(generation, binder, targetKhz, units, cancelled));
                            return;
                        }
                        int[] values = RadioFrequencyReader.read(binder);
                        readValues = values;
                        result = "Valore restituito dal servizio: " + RadioReadPolicy.formatFrequency(values[0])
                            + "\ngetFreq grezzo = " + values[0] + " · getBand = " + values[1]
                            + "\nQuesto valore non conferma quale stazione stai ascoltando.";
                    } catch (Exception e) { result = "Lettura non riuscita: " + e.getClass().getSimpleName() + " — " + e.getMessage(); }
                    finally { liveWorkerActive.set(false); }
                    final String message = result;
                    final int[] actual = readValues;
                    runOnUiThread(() -> {
                        if (generation == liveGeneration && !isDestroyed()) {
                            if (applyRadioValues(actual)) markMonitorReady();
                            finishLive(message);
                        }
                    });
                }, "JancarFrequencyRead").start();
            }
            @Override public void onServiceDisconnected(ComponentName name) {
                if (generation == liveGeneration) finishLive("Servizio radio disconnesso. Nessun tentativo di riavvio.");
            }
            @Override public void onNullBinding(ComponentName name) {
                if (generation == liveGeneration) finishLive("Il servizio non fornisce un collegamento IRadio.");
            }
            @Override public void onBindingDied(ComponentName name) {
                if (generation == liveGeneration) finishLive("Collegamento terminato. Nessun tentativo automatico.");
            }
        };
        try {
            Intent request = new Intent().setComponent(new ComponentName("com.jancar.services", "com.jancar.services.radio.RadioService"));
            // Flags 0: explicitly no BIND_AUTO_CREATE and no service lifetime promotion.
            liveBound = bindService(request, liveConnection, 0);
            if (!liveBound) finishLive("Servizio non disponibile. Apri la radio originale, torna qui e riprova. Non è stato avviato da DriveRadio.");
        } catch (Exception e) { finishLive("Collegamento non riuscito: " + e.getClass().getSimpleName() + " — " + e.getMessage()); }
    }
    private void sendOriginalFm(final int generation, final IBinder binder, final int targetKhz,
                                int units, final java.util.concurrent.atomic.AtomicBoolean cancelled) {
        if (generation != liveGeneration || cancelled.get() || isDestroyed()) return;
        try {
            ComponentName target = new ComponentName(OriginalFmRequest.PACKAGE, OriginalFmRequest.SERVICE);
            ServiceInfo service = getPackageManager().getServiceInfo(target, 0);
            if (!service.enabled || !service.exported || !service.applicationInfo.enabled)
                throw new IllegalStateException("Servizio FM originale non accessibile");
            Intent command = new Intent().setComponent(target);
            command.putExtra(OriginalFmRequest.EXTRA_FREQUENCY, units);
            if (cancelled.get()) return;
            if (sendOriginalCommand(command) == null) throw new IllegalStateException("Servizio FM originale non disponibile");
            frequencyValue.setText("Verifica ascoltando"); lastReadKhz = null;
            liveStatus.setText("Richiesta inviata alla radio originale: " + RadioReadPolicy.formatFrequency(targetKhz)
                + ". Ascolta se cambia stazione. Lettura del valore in corso…");
            liveHandler.postDelayed(() -> {
                if (generation != liveGeneration || cancelled.get() || isDestroyed()) return;
                if (!liveWorkerActive.compareAndSet(false, true)) { finishLive("Lettura già in corso; verifica la stazione originale."); return; }
                new Thread(() -> {
                    int[] values = null; String error = null;
                    try { values = RadioFrequencyReader.read(binder); }
                    catch (Exception e) { error = e.getClass().getSimpleName() + " — " + e.getMessage(); }
                    finally { liveWorkerActive.set(false); }
                    final int[] actual = values; final String failure = error;
                    runOnUiThread(() -> {
                        if (generation != liveGeneration || isDestroyed()) return;
                        if (actual == null) { finishLive("Comando inviato. Lettura non riuscita: " + failure + ". Verifica l’audio dalla radio originale."); return; }
                        if (applyRadioValues(actual)) markMonitorReady();
                        finishLive("Richiesta alla radio originale: " + RadioReadPolicy.formatFrequency(targetKhz)
                            + "\nValore restituito: " + actual[0] + " · banda = " + actual[1]
                            + "\nIl valore a schermo non verifica l’audio. La stazione ascoltata è cambiata?");
                    });
                }, "JancarOriginalReadback").start();
            }, 600);
        } catch (Exception e) { finishLive("Comando FM non riuscito: " + e.getClass().getSimpleName() + " — " + e.getMessage()); }
    }
    private void finishLive(String message) {
        ++liveGeneration;
        if (activeCancellation != null) activeCancellation.set(true);
        if (liveTimeout != null) liveHandler.removeCallbacks(liveTimeout);
        // Unregister this connection only. Never invoke IRadio.close or any audio method.
        if (liveConnection != null) {
            try { unbindService(liveConnection); } catch (IllegalArgumentException ignored) { }
        }
        liveConnection = null; liveBound = false; liveBusy = false;
        readFrequency.setEnabled(true); tuneFrequency.setEnabled(true); analyze.setEnabled(!running); liveStatus.setText(message);
    }
    @Override protected void onStop() {
        if (liveBusy || liveConnection != null) finishLive("Operazione interrotta all’uscita. Nessuna nuova richiesta; verifica la stazione dalla radio originale.");
        super.onStop();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state); state.putBoolean("assisted.pending", assisted.pending); state.putBoolean("assisted.claimed", assisted.claimed); state.putLong("assisted.dueAt", assisted.dueAt); state.putBoolean("awaitingOriginalReturn", awaitingOriginalReturn); state.putStringArrayList("pages", pages); state.putInt("page", page);
    }
}
