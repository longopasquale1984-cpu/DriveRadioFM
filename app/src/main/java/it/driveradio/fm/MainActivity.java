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

/** Diagnostic recovery build: vendor APKs are inspected strictly as file bytes. */
public class MainActivity extends Activity {
    private static final int PAGE_LINES = 13, MAX_DEX_BYTES = 24 * 1024 * 1024;
    private TextView output, counter;
    private Button analyze;
    private ArrayList<String> pages = new ArrayList<>();
    private int page;
    private volatile boolean running;
    private Updater updater;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        updater = new Updater(this);
        getWindow().setStatusBarColor(0xff101924);
        getWindow().setNavigationBarColor(0xff101924);
        LinearLayout root = new LinearLayout(this); root.setOrientation(1);
        root.setPadding(20, 12, 20, 12); root.setBackgroundColor(0xff101924); setContentView(root);
        TextView title = label("DriveRadio FM 0.5 — Solo diagnosi", 24); root.addView(title);
        TextView notice = label("Controlli FM sospesi. Legge soltanto i file delle app Jancar; non avvia servizi, non invia comandi e non carica codice del produttore.", 15);
        root.addView(notice);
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
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout bottom = new LinearLayout(this);
        Button copy = new Button(this); copy.setText("Copia risultato"); bottom.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));
        copy.setOnClickListener(v -> {
            StringBuilder all = new StringBuilder(); for (String p : pages) all.append(p).append("\n\n");
            ((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("DriveRadio diagnosi", all.toString()));
            Toast.makeText(this, "Risultato copiato", Toast.LENGTH_SHORT).show();
        });
        Button update = new Button(this); update.setText("Aggiornamenti"); bottom.addView(update, new LinearLayout.LayoutParams(0, -2, 1));
        update.setOnClickListener(v -> new AlertDialog.Builder(this).setItems(new String[]{"Controlla aggiornamenti", "Installa APK scaricato"}, (d, which) -> {
            if (which == 0) updater.check(true); else updater.install();
        }).show()); root.addView(bottom);
        if (state != null && state.getStringArrayList("pages") != null) { pages = state.getStringArrayList("pages"); page = state.getInt("page", 0); }
        if (pages.isEmpty()) pages.add("Premi Leggi interfaccia audio.\n\nAl termine fotografa la pagina 1.\nSe ci sono altre pagine utili, puoi scorrerle con Dopo.\n\nQuesta versione non riproduce né controlla la radio.\nNon trasmette i risultati su Internet.");
        render();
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
        if (running) return;
        running = true; analyze.setEnabled(false); analyze.setText("Lettura file in corso…");
        new Thread(() -> {
            ArrayList<String> result;
            try { result = collect(); }
            catch (Exception e) { result = new ArrayList<>(); result.add("Lettura non riuscita: " + e.getClass().getSimpleName() + "\n" + e.getMessage()); }
            final ArrayList<String> finished = result;
            runOnUiThread(() -> {
                running = false;
                if (isFinishing() || isDestroyed()) return;
                pages = finished; page = 0; render(); analyze.setEnabled(true); analyze.setText("Ripeti lettura interfaccia audio");
            });
        }, "JancarFileInspector").start();
    }
    private ArrayList<String> collect() throws Exception {
        DexInspector info = new DexInspector(); ArrayList<String> details = new ArrayList<>();
        ArrayList<String> packageSummary = new ArrayList<>(); Set<String> sources = new LinkedHashSet<>();
        PackageManager pm = getPackageManager();
        for (String name : new String[]{"com.jancar.services", "com.jancar.radio"}) {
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
        lines.add("DRIVERADIO 0.5 / SOLA LETTURA");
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
        ArrayList<String> result = new ArrayList<>();
        for (int first = 0; first < lines.size(); first += PAGE_LINES) {
            StringBuilder text = new StringBuilder();
            for (int i = first; i < Math.min(first + PAGE_LINES, lines.size()); i++) text.append(lines.get(i)).append('\n');
            result.add(text.toString());
        }
        return result;
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state); state.putStringArrayList("pages", pages); state.putInt("page", page);
    }
}
