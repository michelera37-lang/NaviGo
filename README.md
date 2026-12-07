# NaviGo

Navigatore Android con trasporto pubblico ATB/TEB di Bergamo.
**Stato: Fase 3 (mappa, posizione, ricerca, percorsi, guida passo-passo con voce).** Il codice della guida non è ancora stato provato su strada.
Stato dettagliato dei moduli: vedi `CONTINUITY.md`.

## Aggiornare il repository con una nuova versione

Decomprimi lo ZIP, poi su GitHub: Add file → Upload files, trascina tutte le cartelle e i file, Commit changes.
I file con lo stesso percorso vengono sostituiti.

## Come provare la navigazione

La prova più semplice è **a piedi**: scegli una destinazione vicina, tocca A piedi, Calcola percorso, Avvia e cammina.
Controlla banner, voce italiana, schermo bloccato (la notifica resta) e uscendo volontariamente dal percorso (ricalcolo).
Se la voce non parte, installa i dati vocali italiani in Impostazioni → Sintesi vocale. Su alcuni telefoni
(Samsung, Xiaomi...) il risparmio batteria può fermare il servizio: escludi l'app dall'ottimizzazione batteria.

## Prima installazione di questa versione

Da questa versione le build di prova usano una firma fissa (`debug.keystore`, pubblica, solo per le prove).
**Disinstalla una volta la vecchia app dal telefono**, poi installa la nuova: da qui in poi gli aggiornamenti si
installeranno sopra senza disinstallare.

## Limiti attuali della ricerca

La ricerca (Nominatim) e il calcolo percorsi (Valhalla FOSSGIS) usano server pubblici adatti solo a prove personali (1 richiesta al secondo per l'intera app, nessuna garanzia).
Prima di distribuire l'app serve un servizio autogestito. Vedi `CONTINUITY.md`.

## Ottenere l'APK (senza installare nulla sul PC)

1. Carica il contenuto di questa cartella nella radice del tuo repository GitHub (branch `main`).
2. Apri la scheda **Actions** del repository: parte il workflow **Android CI**.
3. A build finita, apri l'esecuzione e scarica l'artefatto **app-debug-apk** (ZIP con l'APK dentro).
4. Se la build fallisce, copia l'errore dal log: la prima esecuzione è il vero test, perché questo codice non è mai stato compilato.

## Installare sul telefono

1. Copia l'APK sul telefono.
2. Abilita "Installa app sconosciute" per l'app con cui lo apri (File, Chrome...).
3. Tocca l'APK e installa. È un APK **debug**: serve per prove, non per Google Play.

## APK release firmato (facoltativo)

Crea una keystore (`keytool -genkeypair ...`), poi in *Settings → Secrets and variables → Actions* aggiungi:
`KEYSTORE_BASE64` (keystore in base64), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Con i secret presenti la pipeline produce anche **app-release-apk**. Non committare mai la keystore.

## Compilare in locale (Android Studio)

Apri la cartella con Android Studio e premi Run. Il Gradle wrapper non è incluso (non ho potuto generarlo
offline): la CI usa Gradle 8.10.2. Per crearlo in locale esegui `gradle wrapper --gradle-version 8.10.2`.

## Da cambiare prima di pubblicare

- `applicationId` e `namespace` (ora `it.example.navigator`) dopo la scelta del brand.
- Nome app in `strings.xml`.
