# DriveRadio FM 0.11 — startup code inspection

Observed on the user's RK3326 unit: open and unMute returned in 0.10 but no audible FM output was produced, including after OEM tuning. This does not identify a confirmed cause. The independent startup experiment and its session commands have been removed from this build.

The supported baseline remains: open the original radio, return to DriveRadio via HOME (not Back), then use the verified OEM FmService tuning request. No firmware, MCU, CANBus, boot settings or permissions are changed.

**Leggi avvio audio (solo file)** inspects installed Jancar DEX bytes without loading or executing vendor classes or binding to services. It follows static invoke references from FmService/RadioMainActivity lifecycle methods (bounded depth/node/edge counts), includes relevant string constants and source-related static fields, and skips switch/array payloads using DEX instruction widths. Unsupported opcodes stop that method's trace and are reported. This is not a runtime trace: branches, virtual dispatch, reflection and native code may prevent identifying the actual startup path. Report output is bounded and paginated; a local text copy is retained in private app storage. Nothing is uploaded automatically.

Existing radio-interface inspection, raw frequency reading and manual OEM tuning remain user-triggered. The premium interface mockup remains a design reference and has not been implemented. Build/signature/transport tests cannot verify audible hardware output.

Build uses the preinstalled SDK tools without Maven: tools/build_apk.py. Metadata and parser tests use synthetic DEX fixtures including invoke instructions, switch and array payloads, and source constants. The DEX format reference is https://source.android.com/docs/core/runtime/dalvik-bytecode .


## 0.12 — diagnosi mirata, solo file
La lettura esclude risorse grafiche e classi estranee, individua l’attività originale e mette prima i riferimenti a focus, patch e riproduzione. Include riferimenti asincroni senza attribuire loro un ordine di esecuzione. Non corregge ancora l’avvio audio autonomo e non modifica firmware, MCU, CANBus o impostazioni di avvio.


## 0.13 — dettagli sorgente FM
Diagnosi statica delle chiamate dalla radio al gestore audio: firme complete, registri, costanti e campi nelle cinque istruzioni precedenti. Nessuna propagazione dei valori: salti e rami rendono sconosciuti i parametri runtime. Riepilogo limitato sullo schermo e report completo nei dati privati dell’app. Nessun nuovo comando audio; avvio autonomo ancora non risolto.


## 0.14 — esportazione Jancar
Il pulsante in alto apre il selettore Android per salvare `DriveRadio-Jancar.zip`. Include base APK e split di `com.jancar.radio` e `com.jancar.services`, più i file APK/JAR delle loro librerie condivise dichiarate, con versioni, dimensioni e SHA-256 nel riepilogo. Non copia dati privati delle app. La copia avviene in background e non modifica i file sorgente. In caso di errore tenta di rimuovere solo il documento ZIP parziale appena creato. Al termine Condividi apre il selettore di destinazione Android; nessun invio automatico. Non attiva l’audio e non modifica il sistema o l’avvio.


## 0.15 — avvio assistito e uscita FM
All’apertura, DriveRadio avvia l’attività originale Jancar e dopo circa quattro secondi richiede che il proprio task torni in primo piano. È un avvio assistito: Jancar è visibile durante l’inizializzazione. Non è avvio nascosto o indipendente. Nessun receiver di avvio, nessun servizio permanente, nessuna modifica a impostazioni di sistema.

Il ritorno usa il task di DriveRadio e avviene una sola volta entro un intervallo limitato; timer cancellati all’uscita, alla distruzione e al ritorno manuale. Un task sospeso troppo a lungo o il blocco schermo non provoca un ritorno tardivo. Android o il firmware possono impedire il ripristino del task: in quel caso Home → DriveRadio resta il percorso manuale. Audio e ritorno automatico richiedono prova sul dispositivo.

Esci e ferma FM (anche Indietro) invia esclusivamente al servizio `com.jancar.radio.FmService` l’azione `fmradio.turnoff`, verificata nell’APK installato: onStartCommand la indirizza a powerDownAsync. Non usa IRadio.unMute, che è vuoto nel servizio OEM analizzato. Dopo l’invio apre Home prima di rimuovere il task DriveRadio, per non riportare automaticamente in primo piano l’attività OEM rimasta dietro. Nessun force-stop dei processi Jancar. Una risposta positiva di startService conferma l’invio, non l’effettivo silenzio: verificare ascoltando.

Home, navigatore e altre app mantengono l’ascolto; la rimozione forzata da Recenti non equivale al pulsante Esci. La sintonia esistente non è stata sostituita. Il progetto non incorpora APK o codice decompilato del produttore.
