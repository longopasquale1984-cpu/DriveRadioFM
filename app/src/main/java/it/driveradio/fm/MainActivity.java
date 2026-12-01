package it.driveradio.fm;
import android.app.*;import android.os.*;import android.content.*;import android.content.pm.*;import android.widget.*;import java.util.*;
public class MainActivity extends Activity {
 Updater updater; String report=""; TextView output;
 public void onCreate(Bundle b){super.onCreate(b); LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,16,24,16);ScrollView page=new ScrollView(this);page.addView(l);setContentView(page);TextView t=new TextView(this);t.setText("DriveRadio FM 0.3 — Prova radio Jancar");t.setTextSize(24);l.addView(t);addRadioControls(l);Button scan=new Button(this);scan.setText("Analizza servizi radio");l.addView(scan);Button share=new Button(this);share.setText("Esporta diagnostica");l.addView(share);updater=new Updater(this);Button update=new Button(this);update.setText("Controlla aggiornamenti");l.addView(update);update.setOnClickListener(v->updater.check(true));Button install=new Button(this);install.setText("Installa APK scaricato");l.addView(install);install.setOnClickListener(v->updater.install());updater.check(false);output=new TextView(this);l.addView(output);scan.setOnClickListener(v->scan());share.setOnClickListener(v->{if(report.isEmpty())scan();Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,report);startActivity(Intent.createChooser(i,"Esporta diagnostica"));});}
 TextView radioStatus;
 void addRadioControls(LinearLayout parent){
  TextView info=new TextView(this);
  info.setText("Prova sperimentale: usa il servizio della radio originale. Nessuna conferma automatica della frequenza ricevuta.");
  parent.addView(info);
  LinearLayout row=new LinearLayout(this);
  EditText freq=new EditText(this);
  freq.setSingleLine(true);
  freq.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
  freq.setHint("MHz: 105.3");
  freq.setText(getPreferences(0).getString("frequency", "105.3"));
  row.addView(freq,new LinearLayout.LayoutParams(0,-2,1));
  Button tune=new Button(this);tune.setText("Sintonizza");row.addView(tune);
  parent.addView(row);
  LinearLayout actions=new LinearLayout(this);
  Button previous=new Button(this);previous.setText("Cerca precedente");actions.addView(previous,new LinearLayout.LayoutParams(0,-2,1));
  Button next=new Button(this);next.setText("Cerca successiva");actions.addView(next,new LinearLayout.LayoutParams(0,-2,1));
  Button original=new Button(this);original.setText("Apri radio originale");actions.addView(original,new LinearLayout.LayoutParams(0,-2,1));
  parent.addView(actions);
  radioStatus=new TextView(this);radioStatus.setText("Pronto. Se non senti audio, apri prima la radio originale, poi torna qui con Indietro.");parent.addView(radioStatus);
  tune.setOnClickListener(v->{
   try{
    String value=freq.getText().toString().trim().replace(',', '.');
    java.math.BigDecimal mhz=new java.math.BigDecimal(value);
    if(mhz.compareTo(new java.math.BigDecimal("87.5"))<0||mhz.compareTo(new java.math.BigDecimal("108.0"))>0)throw new IllegalArgumentException();
    int units=mhz.multiply(new java.math.BigDecimal("100")).intValueExact();
    if(units%10!=0)throw new IllegalArgumentException();
    Intent request=new Intent();request.putExtra("fmradio.freq.valid",units);
    if(sendFm(request,"Frequenza richiesta: "+mhz.toPlainString()+" MHz"))getPreferences(0).edit().putString("frequency",value).apply();
   }catch(Exception e){radioStatus.setText("Inserisci una frequenza da 87.5 a 108.0 MHz, a passi di 0.1 (esempio 105.3).");}
  });
  previous.setOnClickListener(v->sendFm(new Intent("fmradio.seek.previous"),"Ricerca precedente richiesta"));
  next.setOnClickListener(v->sendFm(new Intent("fmradio.seek.next"),"Ricerca successiva richiesta"));
  original.setOnClickListener(v->{
   try{Intent launch=getPackageManager().getLaunchIntentForPackage("com.jancar.radio");if(launch==null){radioStatus.setText("App radio originale non trovata.");return;}startActivity(launch);}
   catch(Exception e){radioStatus.setText("Impossibile aprire la radio originale: "+e.getClass().getSimpleName());}
  });
 }
 boolean sendFm(Intent request,String description){
  try{
   ComponentName target=new ComponentName("com.jancar.radio","com.jancar.radio.FmService");
   ServiceInfo service=getPackageManager().getServiceInfo(target,0);
   if(!service.enabled||!service.exported){radioStatus.setText("Il servizio FM originale non e accessibile.");return false;}
   request.setComponent(target);
   ComponentName started=startService(request);
   if(started==null){radioStatus.setText("Servizio FM non disponibile.");return false;}
   radioStatus.setText(description+". Richiesta inviata; verifica ascoltando la radio.");return true;
  }catch(Exception e){radioStatus.setText("Richiesta FM non riuscita: "+e.getClass().getSimpleName()+" — "+String.valueOf(e.getMessage()));return false;}
 }
 void scan(){StringBuilder b=new StringBuilder();b.append("Android ").append(Build.VERSION.RELEASE).append(" SDK ").append(Build.VERSION.SDK_INT).append("\n").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append(" / ").append(Build.HARDWARE).append("\n");PackageManager pm=getPackageManager();for(PackageInfo p:pm.getInstalledPackages(PackageManager.GET_SERVICES|PackageManager.GET_PERMISSIONS)){String label=String.valueOf(p.applicationInfo.loadLabel(pm));String key=(p.packageName+" "+label).toLowerCase(Locale.ROOT);boolean match=key.matches(".*(radio|tuner|mcu|cya|rk01|broadcast|fmradio).*");if(p.services!=null)for(ServiceInfo si:p.services)if(si.name.toLowerCase(Locale.ROOT).matches(".*(radio|tuner|mcu).*"))match=true;if(!match)continue;b.append("\n").append(label).append(" — ").append(p.packageName).append("\n");if(p.services!=null)for(ServiceInfo si:p.services)b.append("Servizio: ").append(si.name).append(" exported=").append(si.exported).append(" permission=").append(si.permission).append("\n");if(p.requestedPermissions!=null)for(String perm:p.requestedPermissions)b.append("Permesso richiesto: ").append(perm).append("\n");}b.append("\nQuesta scansione legge solo informazioni sui pacchetti. I pulsanti FM inviano richieste al servizio radio originale; la ricezione va verificata ascoltando.");report=b.toString();output.setText(report);}
}