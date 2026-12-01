package it.driveradio.fm;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
    private static final int BG = 0xff0a111c, PANEL = 0xff131f30;
    private static final int TEXT = 0xfff1f5fb, MUTED = 0xffa4b3c8, CYAN = 0xff56dfd5;
    private static final int SLOT_COUNT = 12, PICK_LOGO = 104;
    private Updater updater;
    private SharedPreferences prefs;
    private LinearLayout favorites;
    private TextView frequency, station, frequencyLabel, status;
    private FrameLayout heroLogo;
    private int displayedUnits, selectedSlot = -1, pendingLogoSlot = -1;
    private String displayedName = "Radio FM", displayedLabel = "Ultima frequenza richiesta";
    private final Map<String, Bitmap> bundledLogos = new HashMap<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getPreferences(0);
        updater = new Updater(this);
        try { displayedUnits = FmFrequency.parse(prefs.getString("frequency", "105.3")); }
        catch (RuntimeException ignored) { displayedUnits = 10530; }
        if (state != null) {
            displayedUnits = state.getInt("units", displayedUnits);
            selectedSlot = state.getInt("slot", -1);
            pendingLogoSlot = state.getInt("pendingLogo", -1);
            displayedName = state.getString("name", "Radio FM");
            displayedLabel = state.getString("label", displayedLabel);
        }
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        buildScreen();
        updater.check(false);
    }

    private int dp(float value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int color, int border) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(18));
        if (border != 0) d.setStroke(dp(1), border);
        return d;
    }
    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        return t;
    }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private Button button(String value, boolean primary) {
        Button b = new Button(this); b.setText(value); b.setAllCaps(false); b.setTextSize(16);
        b.setTextColor(primary ? BG : TEXT); b.setMinHeight(dp(52));
        b.setBackground(shape(primary ? CYAN : PANEL, primary ? 0 : 0xff293a50));
        b.setPadding(dp(12), dp(6), dp(12), dp(6));
        return b;
    }
    private void addWeighted(LinearLayout row, View view, int height) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, height, 1);
        p.setMargins(dp(4), dp(4), dp(4), dp(4)); row.addView(view, p);
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        LinearLayout root = column(); root.setPadding(dp(20), dp(12), dp(20), dp(16));
        scroll.addView(root); setContentView(scroll);
        LinearLayout header = new LinearLayout(this); header.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = text("DriveRadio FM", 23, TEXT); brand.setTypeface(null, Typeface.BOLD);
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView version = text("0.4  •  JANCAR", 12, MUTED); version.setPadding(dp(10), 0, dp(12), 0); header.addView(version);
        Button settings = button("Opzioni", false); header.addView(settings, new LinearLayout.LayoutParams(-2, dp(48)));
        settings.setOnClickListener(v -> showOptions()); root.addView(header);

        LinearLayout hero = new LinearLayout(this); hero.setGravity(Gravity.CENTER_VERTICAL);
        hero.setPadding(dp(18), dp(12), dp(18), dp(12)); hero.setBackground(shape(PANEL, 0xff293a50));
        LinearLayout.LayoutParams heroParams = new LinearLayout.LayoutParams(-1, -2);
        heroParams.setMargins(0, dp(12), 0, dp(8)); root.addView(hero, heroParams);
        boolean narrow = getResources().getConfiguration().screenWidthDp < 600;
        heroLogo = new FrameLayout(this);
        int logoSize = narrow ? 76 : 108;
        hero.addView(heroLogo, new LinearLayout.LayoutParams(dp(logoSize), dp(logoSize)));
        LinearLayout details = column(); details.setPadding(dp(20), 0, 0, 0);
        hero.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        frequencyLabel = text("", 12, MUTED); details.addView(frequencyLabel);
        frequency = text("", narrow ? 49 : 68, TEXT); frequency.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        frequency.setSingleLine(true); frequency.setGravity(Gravity.CENTER_VERTICAL); details.addView(frequency);
        station = text("", 19, CYAN); station.setSingleLine(true); details.addView(station);
        refreshHero();

        LinearLayout controls = new LinearLayout(this);
        Button previous = button("◀  Cerca", false), tune = button("Frequenza", true), next = button("Cerca  ▶", false);
        addWeighted(controls, previous, dp(56)); addWeighted(controls, tune, dp(56)); addWeighted(controls, next, dp(56));
        previous.setOnClickListener(v -> seek(false)); next.setOnClickListener(v -> seek(true)); tune.setOnClickListener(v -> showTune());
        root.addView(controls);
        status = text("Pronto. Se manca l’audio: Opzioni → Apri radio originale, poi torna con Indietro.", 13, MUTED);
        status.setPadding(dp(4), dp(6), dp(4), dp(6)); root.addView(status);
        LinearLayout favoriteHeader = new LinearLayout(this); favoriteHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("I tuoi preferiti", 20, TEXT); title.setTypeface(null, Typeface.BOLD);
        favoriteHeader.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        Button save = button("＋ Salva", false); favoriteHeader.addView(save, new LinearLayout.LayoutParams(-2, dp(48)));
        save.setOnClickListener(v -> showSave()); root.addView(favoriteHeader);
        favorites = column(); root.addView(favorites); refreshFavorites();
        TextView hint = text("Tocca un posto libero per aggiungere una stazione. Tieni premuto un preferito per modificarlo o cambiare logo.", 12, MUTED);
        hint.setPadding(dp(4), dp(8), dp(4), 0); root.addView(hint);
    }

    private int savedUnits(int slot) { return prefs.getInt("preset." + slot + ".frequency", 0); }
    private String savedName(int slot) { return prefs.getString("preset." + slot + ".name", "Radio FM"); }
    private String savedLogo(int slot) { return prefs.getString("preset." + slot + ".logo", "auto"); }
    private boolean occupied(int slot) { return savedUnits(slot) != 0; }
    private String automaticLogo(String name) {
        String key = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        if (key.equals("105") || key.equals("radio105")) return "radio105";
        if (key.equals("rds") || key.startsWith("rds100")) return "rds";
        return "fm";
    }
    private Bitmap loadLogo(int slot, String name) {
        String key = slot >= 0 ? savedLogo(slot) : "auto";
        if (key.equals("custom") && slot >= 0) {
            Bitmap image = BitmapFactory.decodeFile(new File(getFilesDir(), "logo-" + slot + ".png").getPath());
            if (image != null) return image;
        }
        if (key.equals("auto") || key.equals("custom")) key = automaticLogo(name);
        if (key.equals("fm")) return null;
        if (!bundledLogos.containsKey(key)) {
            try (InputStream in = getAssets().open("logos/" + key + ".png")) {
                bundledLogos.put(key, BitmapFactory.decodeStream(in));
            } catch (IOException ignored) { bundledLogos.put(key, null); }
        }
        return bundledLogos.get(key);
    }
    private View logo(int slot, String name, int size) {
        Bitmap image = loadLogo(slot, name);
        if (image != null) {
            ImageView view = new ImageView(this); view.setImageBitmap(image); view.setScaleType(ImageView.ScaleType.FIT_CENTER);
            view.setPadding(dp(6), dp(6), dp(6), dp(6)); view.setBackground(shape(0xfff4f6fb, 0));
            view.setContentDescription("Logo " + name); return view;
        }
        TextView icon = text("FM", size > 80 ? 30 : 20, CYAN); icon.setGravity(Gravity.CENTER);
        icon.setTypeface(null, Typeface.BOLD); icon.setBackground(shape(0xff20394a, 0));
        icon.setContentDescription("Radio FM"); return icon;
    }
    private void refreshHero() {
        frequencyLabel.setText(displayedLabel);
        frequency.setText(displayedUnits > 0 ? FmFrequency.format(displayedUnits) + " MHz" : "— MHz");
        station.setText(displayedName);
        heroLogo.removeAllViews(); heroLogo.addView(logo(selectedSlot, displayedName, 108), new FrameLayout.LayoutParams(-1, -1));
    }
    private void refreshFavorites() {
        favorites.removeAllViews();
        int columns = getResources().getConfiguration().screenWidthDp >= 720 ? 4 : (getResources().getConfiguration().screenWidthDp >= 600 ? 3 : 2);
        for (int first = 0; first < SLOT_COUNT; first += columns) {
            LinearLayout row = new LinearLayout(this); favorites.addView(row);
            for (int c = 0; c < columns; c++) {
                final int slot = first + c;
                if (slot >= SLOT_COUNT) { addWeighted(row, new View(this), dp(94)); continue; }
                LinearLayout tile = new LinearLayout(this); tile.setGravity(Gravity.CENTER_VERTICAL);
                tile.setPadding(dp(10), dp(8), dp(10), dp(8));
                tile.setBackground(shape(PANEL, selectedSlot == slot ? CYAN : 0xff293a50));
                tile.setClickable(true); tile.setFocusable(true);
                if (occupied(slot)) {
                    tile.addView(logo(slot, savedName(slot), 48), new LinearLayout.LayoutParams(dp(48), dp(48)));
                    LinearLayout labels = column(); labels.setPadding(dp(10), 0, 0, 0);
                    TextView name = text(savedName(slot), 15, TEXT); name.setSingleLine(true); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    labels.addView(name); labels.addView(text(FmFrequency.format(savedUnits(slot)) + " MHz", 17, MUTED));
                    tile.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
                    tile.setContentDescription(savedName(slot) + ", " + FmFrequency.format(savedUnits(slot)) + " MHz");
                    tile.setOnClickListener(v -> tuneTo(savedUnits(slot), slot, savedName(slot)));
                    tile.setOnLongClickListener(v -> { showPresetMenu(slot); return true; });
                } else {
                    TextView empty = text("＋  Preferito " + (slot + 1), 15, MUTED); empty.setGravity(Gravity.CENTER);
                    tile.addView(empty, new LinearLayout.LayoutParams(-1, -1));
                    tile.setContentDescription("Aggiungi preferito " + (slot + 1));
                    tile.setOnClickListener(v -> editPreset(slot, false));
                }
                addWeighted(row, tile, dp(94));
            }
        }
    }

    private EditText input(String hint, String value, boolean numeric) {
        EditText field = new EditText(this); field.setSingleLine(true); field.setHint(hint); field.setText(value);
        if (numeric) field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        return field;
    }
    private LinearLayout dialogBody() {
        LinearLayout body = column(); body.setPadding(dp(24), dp(8), dp(24), dp(8)); return body;
    }
    private void showTune() {
        LinearLayout body = dialogBody(); body.addView(text("Da 87.5 a 108.0 MHz, a passi di 0.1", 14, 0xffcccccc));
        EditText field = input("Frequenza MHz", prefs.getString("frequency", "105.3"), true); body.addView(field);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Sintonizza frequenza").setView(body)
            .setPositiveButton("Sintonizza", null).setNegativeButton("Annulla", null).create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w -> {
            try { int units = FmFrequency.parse(field.getText().toString());
                if (tuneTo(units, -1, "Radio FM")) dialog.dismiss();
            } catch (RuntimeException e) { field.setError("Esempio: 105.3. Intervallo 87.5–108.0."); }
        })); dialog.show();
    }
    private boolean sendFm(Intent request, String description) {
        try {
            ComponentName target = new ComponentName("com.jancar.radio", "com.jancar.radio.FmService");
            ServiceInfo service = getPackageManager().getServiceInfo(target, 0);
            if (!service.enabled || !service.exported) throw new IllegalStateException("Servizio FM non accessibile");
            request.setComponent(target);
            if (startService(request) == null) throw new IllegalStateException("Servizio FM non disponibile");
            status.setText(description); status.setTextColor(CYAN); return true;
        } catch (Exception e) {
            status.setText("Richiesta non riuscita: " + e.getClass().getSimpleName() + " — " + String.valueOf(e.getMessage()));
            status.setTextColor(0xffffb6a4); return false;
        }
    }
    private boolean tuneTo(int units, int slot, String name) {
        Intent request = new Intent(); request.putExtra("fmradio.freq.valid", units);
        if (!sendFm(request, "Richiesta inviata: " + FmFrequency.format(units) + " MHz. Verifica ascoltando.")) return false;
        displayedUnits = units; selectedSlot = slot; displayedName = name; displayedLabel = "Frequenza richiesta";
        prefs.edit().putString("frequency", FmFrequency.format(units)).apply(); refreshHero(); refreshFavorites(); return true;
    }
    private void seek(boolean next) {
        if (!sendFm(new Intent(next ? "fmradio.seek.next" : "fmradio.seek.previous"), "Ricerca inviata. La frequenza trovata non è ancora letta dall’app.")) return;
        displayedUnits = 0; selectedSlot = -1; displayedName = "Ricerca stazione"; displayedLabel = "Frequenza non disponibile";
        refreshHero(); refreshFavorites();
    }
    private void showSave() {
        String[] items = new String[SLOT_COUNT];
        for (int i = 0; i < SLOT_COUNT; i++) items[i] = (i + 1) + ". " + (occupied(i) ? savedName(i) + " · " + FmFrequency.format(savedUnits(i)) : "Posto libero");
        new AlertDialog.Builder(this).setTitle("Salva in quale preferito?").setItems(items, (d, slot) -> editPreset(slot, true))
            .setNegativeButton("Annulla", null).show();
    }
    private void editPreset(int slot, boolean useCurrent) {
        boolean useExisting = occupied(slot) && !useCurrent;
        LinearLayout body = dialogBody();
        EditText name = input("Nome stazione", useExisting ? savedName(slot) : "", false);
        int initial = useExisting ? savedUnits(slot) : displayedUnits;
        EditText freq = input("Frequenza MHz", initial > 0 ? FmFrequency.format(initial) : "", true);
        body.addView(name); body.addView(freq);
        body.addView(text("Dopo una ricerca, inserisci la frequenza vista sulla radio originale. Il nome e il logo sono scelti da te.", 13, 0xffcccccc));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Preferito " + (slot + 1)).setView(body)
            .setPositiveButton("Salva", null).setNegativeButton("Annulla", null).create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(w -> {
            try {
                int units = FmFrequency.parse(freq.getText().toString());
                String label = name.getText().toString().trim(); if (label.isEmpty()) label = "FM " + FmFrequency.format(units);
                SharedPreferences.Editor editor = prefs.edit().putInt("preset." + slot + ".frequency", units).putString("preset." + slot + ".name", label);
                if (!useExisting) { editor.putString("preset." + slot + ".logo", "auto"); }
                editor.apply();
                if (!useExisting) new File(getFilesDir(), "logo-" + slot + ".png").delete();
                // Editing a preset does not retune the receiver or change the current frequency label.
                if (selectedSlot == slot) { selectedSlot = -1; displayedName = "Radio FM"; refreshHero(); }
                refreshFavorites(); dialog.dismiss();
            } catch (RuntimeException e) { freq.setError("Inserisci 87.5–108.0 MHz, a passi di 0.1."); }
        })); dialog.show();
    }
    private void showPresetMenu(int slot) {
        new AlertDialog.Builder(this).setTitle(savedName(slot)).setItems(new String[]{"Modifica nome e frequenza", "Cambia logo", "Elimina preferito"}, (d, choice) -> {
            if (choice == 0) editPreset(slot, false);
            else if (choice == 1) chooseLogo(slot);
            else new AlertDialog.Builder(this).setTitle("Eliminare questo preferito?").setMessage(savedName(slot))
                .setPositiveButton("Elimina", (q, w) -> {
                    prefs.edit().remove("preset." + slot + ".frequency").remove("preset." + slot + ".name").remove("preset." + slot + ".logo").apply();
                    new File(getFilesDir(), "logo-" + slot + ".png").delete();
                    if (selectedSlot == slot) { selectedSlot = -1; displayedName = "Radio FM"; refreshHero(); }
                    refreshFavorites();
                }).setNegativeButton("Annulla", null).show();
        }).show();
    }
    private void chooseLogo(int slot) {
        new AlertDialog.Builder(this).setTitle("Logo del preferito").setItems(new String[]{"Automatico dal nome (105 / RDS)", "Icona FM", "Radio 105", "RDS", "Scegli immagine dal dispositivo"}, (d, choice) -> {
            if (choice == 4) {
                pendingLogoSlot = slot;
                try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), PICK_LOGO); }
                catch (Exception e) { pendingLogoSlot = -1; Toast.makeText(this, "Selettore immagini non disponibile", Toast.LENGTH_LONG).show(); }
            } else {
                String[] keys = {"auto", "fm", "radio105", "rds"};
                prefs.edit().putString("preset." + slot + ".logo", keys[choice]).apply(); refreshFavorites(); refreshHero();
            }
        }).show();
    }
    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_LOGO) return;
        final int slot = pendingLogoSlot; pendingLogoSlot = -1;
        if (resultCode != RESULT_OK || data == null || data.getData() == null || slot < 0 || !occupied(slot)) return;
        final Uri uri = data.getData();
        new Thread(() -> {
            File temporary = new File(getCacheDir(), "preset-logo-" + slot + ".tmp");
            Bitmap bitmap = null;
            try {
                BitmapFactory.Options options = new BitmapFactory.Options(); options.inJustDecodeBounds = true;
                try (InputStream in = getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(in, null, options); }
                if (options.outWidth < 1 || options.outHeight < 1) throw new IOException("Immagine non leggibile");
                options.inSampleSize = 1;
                while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > 512) options.inSampleSize *= 2;
                options.inJustDecodeBounds = false;
                try (InputStream in = getContentResolver().openInputStream(uri)) { bitmap = BitmapFactory.decodeStream(in, null, options); }
                if (bitmap == null) throw new IOException("Formato immagine non supportato");
                try (OutputStream out = new FileOutputStream(temporary)) { if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException("Salvataggio non riuscito"); }
                if (!temporary.renameTo(new File(getFilesDir(), "logo-" + slot + ".png"))) {
                    // cacheDir and filesDir can be on different mounts on vendor ROMs.
                    try (InputStream in = new FileInputStream(temporary); OutputStream out = new FileOutputStream(new File(getFilesDir(), "logo-" + slot + ".png"))) {
                        byte[] buffer = new byte[8192]; int n; while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                    }
                }
                runOnUiThread(() -> { if (!isFinishing() && occupied(slot)) { prefs.edit().putString("preset." + slot + ".logo", "custom").apply(); refreshFavorites(); refreshHero(); } });
            } catch (Exception e) { runOnUiThread(() -> Toast.makeText(this, "Logo non importato: " + e.getMessage(), Toast.LENGTH_LONG).show()); }
            finally { temporary.delete(); if (bitmap != null) bitmap.recycle(); }
        }).start();
    }
    private void showOptions() {
        new AlertDialog.Builder(this).setTitle("DriveRadio FM 0.4").setItems(new String[]{"Apri radio originale", "Controlla aggiornamenti", "Installa APK scaricato", "Diagnostica", "Come usare DriveRadio"}, (d, choice) -> {
            if (choice == 0) {
                try { Intent launch = getPackageManager().getLaunchIntentForPackage("com.jancar.radio"); if (launch == null) throw new IllegalStateException("Radio originale non trovata"); startActivity(launch); }
                catch (Exception e) { status.setText("Impossibile aprire radio originale: " + e.getMessage()); }
            } else if (choice == 1) updater.check(true);
            else if (choice == 2) updater.install();
            else if (choice == 3) showDiagnostics();
            else new AlertDialog.Builder(this).setTitle("Come usare DriveRadio")
                .setMessage("Frequenza: inserisci i MHz e premi Sintonizza.\n\nCerca: usa i comandi FM già provati. Dopo la ricerca la frequenza resta sconosciuta: nessun dato RDS viene simulato.\n\nPreferiti: tocca un posto libero e inserisci nome e frequenza. Tieni premuto per modificare o scegliere un logo. 105 e RDS hanno loghi inclusi, disponibili anche senza Internet. Gli altri loghi possono essere scelti dalle immagini del dispositivo.\n\nSe manca audio, apri la radio originale e torna con Indietro.\n\nComandi al volante non ancora verificati. Aggiornamenti: Opzioni → Controlla aggiornamenti.")
                .setPositiveButton("Chiudi", null).show();
        }).show();
    }
    private void showDiagnostics() {
        StringBuilder report = new StringBuilder("DriveRadio FM 0.4\nAndroid ").append(Build.VERSION.RELEASE).append(" SDK ").append(Build.VERSION.SDK_INT)
            .append("\n").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(" / ").append(Build.HARDWARE).append('\n');
        PackageManager pm = getPackageManager();
        for (PackageInfo p : pm.getInstalledPackages(PackageManager.GET_SERVICES | PackageManager.GET_PERMISSIONS)) {
            String key = p.packageName.toLowerCase(Locale.ROOT);
            if (!key.contains("radio") && !key.contains("jancar")) continue;
            report.append('\n').append(p.packageName).append('\n');
            if (p.services != null) for (ServiceInfo service : p.services) report.append(service.name).append(" exported=").append(service.exported).append(" permission=").append(service.permission).append('\n');
        }
        report.append("\nQuesta scansione legge solo informazioni sui pacchetti. I pulsanti FM inviano richieste al servizio radio originale.");
        String value = report.toString(); TextView output = text(value, 14, 0xffeeeeee); output.setTextIsSelectable(true); output.setPadding(dp(16), dp(8), dp(16), dp(8));
        ScrollView scroll = new ScrollView(this); scroll.addView(output);
        new AlertDialog.Builder(this).setTitle("Diagnostica").setView(scroll).setPositiveButton("Chiudi", null).setNeutralButton("Condividi", (d, w) -> {
            try { Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, value); startActivity(Intent.createChooser(i, "Esporta diagnostica")); }
            catch (Exception e) { Toast.makeText(this, "Nessuna app per condividere", Toast.LENGTH_LONG).show(); }
        }).show();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state); state.putInt("units", displayedUnits); state.putInt("slot", selectedSlot);
        state.putInt("pendingLogo", pendingLogoSlot); state.putString("name", displayedName); state.putString("label", displayedLabel);
    }
}
