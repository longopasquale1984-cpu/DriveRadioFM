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


## 0.16 — sincronizzazione della frequenza
La schermata legge automaticamente la frequenza dal servizio già attivo, circa una volta al secondo mentre DriveRadio è visibile. Questo comprende cambi causati dai comandi esterni, senza richiedere Leggi valore radio. Solo getter IRadio già verificati (4/6); nessuna registrazione di callback tramite open e nessuna nuova scrittura al servizio.

La prima lettura dopo ogni ritorno verifica i metadati con il percorso esistente. Dopo una lettura valida mantiene un secondo collegamento con flags 0 per il monitoraggio, evitando la rilettura degli APK a ogni secondo. Il monitor non modifica i controlli o i messaggi dell’operazione manuale; non pubblica risultati durante sintonia/diagnosi/esportazione né dopo una successiva operazione manuale, cambio di schermata o riconnessione. C’è al massimo una lettura del monitor in volo; una chiamata Binder bloccata non genera altri thread.

Il monitor viene scollegato in onPause e all’uscita, senza fermare FM. Se il servizio cade, torna alla validazione prima di riconnettersi. Un messaggio distingue l’ultima frequenza letta da un aggiornamento valido. L’avvio automatico assistito della 0.15 mantiene la precedenza: il monitor inizia dopo il suo ritorno, non prima. Verificare sull’autoradio che un cambio dai comandi aggiorni la cifra entro circa un secondo.


## 0.17 — interfaccia FM grafite
Schermata FM con pannelli metallici, frequenza grande, scala luminosa selezionabile, ricerca stazione precedente/successiva e passi da 100 kHz. La frequenza e l’indicatore seguono la lettura della 0.16, compresi i cambi dai comandi dell’autoradio. Avvio assistito e uscita restano quelli verificati della 0.15/0.16.

Salva memorizza un preferito fra 12 posizioni, in due pagine da sei. Nome, frequenza e logo sono modificabili; pressione prolungata per modificare/eliminare. I preferiti restano in SharedPreferences private e separati da ogni precedente impostazione. Nessuna frequenza inventata o locale preimpostata. Nomi e loghi identificano un’assegnazione dell’utente a una frequenza, non RDS verificato.

I sei loghi sono inclusi offline (fonti in LOGO_SOURCES.md); altri nomi usano una sigla. Impostazioni conserva riavvio assistito, frequenza manuale, esportazione e schermata diagnostica; Indietro dalla diagnostica torna alla radio. Il pulsante di accensione e Indietro dalla schermata radio usano Esci e ferma FM. Aggiornamenti resta in alto.

La nuova presentazione usa contenuti HTML/CSS/JS inclusi nell’APK, serviti da un WebViewClient locale a un’origine fissa, senza caricamenti di rete, file/content URL, form o navigazioni esterne. Il bridge accetta solo azioni radio predefinite, elaborate sul thread UI e validate nuovamente lato nativo. Non carica né esegue codice Jancar. La ricerca usa solo le azioni OEM seek next/previous osservate negli APK e già provate nelle prime versioni, senza transazioni hardware dirette. Ogni tocco invia una sola richiesta, limitata a una al secondo.


## 0.18 — Verifica preliminare per il controllo indipendente

In **Impostazioni → Verifica accesso sintonizzatore** vengono mostrati i permessi reali di DriveRadio sul nodo `/dev/fm`, i permessi audio gia concessi e l architettura della libreria FM presente nell APK Jancar installato. Il risultato si puo copiare con **Copia risultato**. La verifica esamina solo metadati e 20 byte di intestazione ELF: nessuna apertura del dispositivo, esecuzione di librerie proprietarie o nuovo comando hardware. Non richiede nuovi permessi, root o modifiche al sistema.

La presenza dei permessi di lettura/scrittura non dimostra l accesso ioctl, la compatibilita SELinux, il funzionamento audio o la ricezione dei comandi al volante. Un permesso audio negato e un limite di questa installazione, non una diagnosi definitiva di impossibilita. L app resta in modalita assistita come nella 0.17, con tutti i 12 preferiti preservati.

L analisi dei file originali Jancar 168 / servizi 300 identifica `RkFMJni` e `liba1000.so` per il percorso Rockchip, con il nodo `/dev/fm`. La specifica radio effettivamente installata puo usare un altro percorso: questa verifica non assume che un nodo mancante significhi assenza di hardware FM.


## 0.19 — Verifica root integrata

Aprire **Impostazioni → Verifica root**. Il controllo si avvia solo da questo menu e prova una sola esecuzione di `su -c /system/bin/id`, con limite di 20 secondi e annullamento. Un eventuale gestore root puo chiedere il consenso sul dispositivo. Nessun comando di scrittura, modifica di permessi, installazione, mount o aggiornamento del sistema viene eseguito.

Root viene confermato soltanto se il comando termina con codice 0 e restituisce `uid=0` su stdout. Presenza di Magisk/SuperSU, esistenza di su, errori, timeout o una risposta con altro UID non confermano il root; neppure l assenza di tali indizi prova che il dispositivo non abbia root. Output limitato a 2048 byte per canale. Il risultato si puo copiare o visualizzare nei dettagli.

La verifica non apre il driver FM e non prova l audio indipendente. Tutte le funzioni della 0.18 rimangono disponibili. I test usano processi simulati: non eseguono su sulla macchina di compilazione.


## 0.20 — Prova reale di ascolto senza root

**Impostazioni → Prova ascolto FM diretto** arresta FM mediante la richiesta OEM gia verificata, attende 1,2 secondi, e tenta realmente apertura/accensione/sintonia tramite i simboli JNI `RkFMJni` della libreria installata. Richiede il permesso normale `MODIFY_AUDIO_SETTINGS`; non richiede microfono o root e non esegue AudioRecord.

La libreria proprietaria **non e inclusa nel progetto o APK**: viene letta soltanto dall APK `com.jancar.radio` installato, ARM 32 bit, dimensione 26172 byte e SHA256 `dbb8cef65fedc5d746646ab9b4ae2085ec775cc76c6e1c645719584197b1e6a7`. Versioni diverse sono rifiutate. I byte sono copiati nella cache privata, resi di sola lettura, caricati e rimossi dal filesystem.

Il tentativo audio usa esclusivamente il ramo bypass `HDMIin_enable=true/false` presente in `RKAudioStream._start/stop`. Nel file originale esaminato la selezione corrente e fissata al ramo 6, che usa CAMCORDER e proprieta di sistema: la presenza del ramo bypass **non dimostra** che sia utilizzabile su questa autoradio. La prova verifica questa possibilita senza duplicare il ramo di acquisizione CAMCORDER, senza leggere il microfono e senza modificare proprieta di sistema. L accettazione di una chiamata al driver non dimostra l ascolto: la schermata chiede conferma all utente solo dopo almeno un cambio frequenza.

La prova dura al massimo 20 secondi, in un Activity non esportata e in un processo privato separato. Stop/uscita/perdita focus avviano il ripristino; se il codice nativo non risponde, dopo 3 secondi viene terminato soltanto il processo privato. Main attende che quel processo termini, ripristina il bypass precedente e richiede l avvio assistito originale. Il risultato rimane disponibile nel rapporto; nessuna modalita indipendente permanente viene abilitata automaticamente. Non viene verificata l effettiva esclusivita del driver rispetto al processo Jancar ancora residente, ne la gestione dei comandi al volante.

La 0.20 non e dichiarata una sostituzione completa della radio originale: fornisce un tentativo reale di sintonia/ascolto per verificare il percorso senza root, preservando il funzionamento precedente.


## 0.21 — Prova con Jancar arrestata e riavvio completo

La 0.20 poteva essere influenzata dall inizializzazione precedente di Jancar. La 0.21 rimuove l avvio automatico originale e il ripristino automatico della radio originale al termine della prova. Nella sessione indipendente non esegue bind, letture Binder o richieste al servizio radio OEM. I comandi abituali restano disponibili solo dopo un avvio assistito richiesto manualmente; una nuova sessione si apre indipendente.

Preparazione: **Impostazioni → Prova FM indipendente → Apri impostazioni Jancar → Arresto forzato**. Tornare in DriveRadio per registrare lo stato Android `FLAG_STOPPED`. Eseguire un riavvio completo Android, poi riaprire DriveRadio senza aprire Jancar e tornare alla prova. Non basta standby o spegnimento del quadro. La prova richiede che il contatore `boot_count` sia successivo a quello osservato con Jancar arrestata. Metadati mancanti, stesso boot o Jancar riattivata bloccano/invalidano la prova. Il processo di prova ricontrolla FLAG_STOPPED durante e alla fine, e Main verifica nuovamente il risultato.

DriveRadio non puo premere Arresto forzato o riavviare Android per conto dell utente: non possiede quei privilegi. Se il firmware riavvia Jancar indipendentemente da DriveRadio, la prova non viene presentata come valida. Il controllo si riferisce al pacchetto `com.jancar.radio`, non all assenza di tutti i servizi hardware di sistema. Non prova da solo l assenza di un processo condiviso o ogni forma di inizializzazione a livello firmware.

La libreria proprietaria viene letta come file dal suo APK installato e caricata nel processo privato DriveRadio; non vengono avviati Application, Activity o Service dell app originale. Il test continua a richiedere conferma umana di ascolto/cambio frequenza e non abilita automaticamente una modalita indipendente permanente. Tutti i limiti driver e la durata della 0.20 restano validi.


## 0.22 — Prova dopo arresto, senza ciclo di riavvio

Il riavvio richiesto dalla 0.21 poteva riattivare Jancar e azzerare la preparazione, creando un ciclo. La 0.22 consente la **prova dopo arresto forzato nello stesso boot**: Impostazioni → Prova FM diretta → Apri impostazioni Jancar → Forza interruzione, poi tornare in DriveRadio e avviare la prova senza riavviare Android. Se Jancar risulta gia arrestata, viene proposta direttamente la frequenza.

FLAG_STOPPED rimane obbligatorio prima, durante e dopo; un errore nel leggere lo stato e trattato come mancata conferma, non come successo. Il contatore di boot e informativo: mancante, uguale o inferiore non blocca un pacchetto arrestato. I report distinguono il test dopo arresto da quello con un riavvio osservato. Entrambi mantengono il limite esplicito: **non dimostrano l avvio autonomo completo o l assenza di inizializzazione precedente a livello hardware/firmware**.

Restano invariati l assenza di avvio automatico OEM, il divieto di comandi/bind OEM nella sessione diretta, l invalidazione quando Jancar torna attiva, il processo privato da 20 secondi, l hash e i limiti del driver e il ripristino del solo bypass senza rilanciare Jancar. Il test richiede ancora verifica umana dell ascolto/cambio frequenza e non abilita automaticamente un backend indipendente permanente.
