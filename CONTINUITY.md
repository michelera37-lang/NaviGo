# Documento di continuità

Aggiornato alla fine della Fase 2 (codice scritto, in attesa della prima build). Serve a riprendere il lavoro se il contesto della conversazione si perde.

## Obiettivo
Navigatore Android gratuito (Kotlin, Compose, Material 3) con mappa, navigazione, trasporto pubblico ATB/TEB
di Bergamo, offline e assistente AI. Specifica completa nel "Master Project" dell'utente (18 sezioni + sezione 21 APK).

## Regole non negoziabili (dal brief)
- Mai orari, partenze o avvisi inventati. Ogni dato di trasporto dichiara se è: programmato, tempo reale, stima, non disponibile.
- Nessun bus simulato sulla mappa senza dati di posizione reali.
- Nessun traffico "live" senza fonte aggiornata.
- Niente scraping aggressivo, niente API private dell'app ATB, niente aggiramento di autenticazioni.
- Ogni dato mostra data di ultimo aggiornamento e validità. Dati scaduti non presentati come attivi.
- Non dichiarare completato un modulo con solo la schermata; non dichiarare APK mai generati.
- Nessuna password o chiave nel codice.

## Esito analisi fonti (Fase 1)
Verificato:
- Dataset ufficiale ATB sul NAP nazionale (cciss.it), asset 131309, NeTEx profilo italiano/Lombardia livello 1,
  gz:xml. Contiene fermate, calendario operativo, linee/percorsi, orari, operatori.
  Download: https://www.cciss.it/nap/mmtis/public/api/v1/download/blob/Asset/131309/resource
- Esiste anche Bergamo Trasporti Sud (extraurbano), asset 131531. NON è TEB.

NON verificato / aperto:
- Licenza d'uso del NeTEx ATB sul NAP (da leggere prima di ridistribuire i dati).
- Se la T1 TEB è già nel NeTEx ATB o se TEB ha un dataset proprio (da aprire il file e controllare).
- Feed GTFS ufficiale: non trovato.
- Tempo reale (GTFS-RT/SIRI): non trovato pubblico. ATB ha dati real-time interni (display alle pensiline).
  Serve richiesta ad ATB; E015 richiede adesione e autorizzazione del titolare dei dati.
- Avvisi di servizio: solo testo sul sito ATB, nessun feed strutturato trovato.
- Non analizzati in dettaglio: PDF orari, mappe di rete, catalogo E015, condizioni d'uso del sito ATB.

## Decisioni tecniche
- Build: Gradle Kotlin DSL, version catalog, AGP 8.7.3, Kotlin 2.2.10 (alzato nella Fase 2 perché MapLibre 13.x è compilato con Kotlin 2.2), Compose BOM 2024.10.01, minSdk 26, target/compile 35.
- CI: GitHub Actions con Gradle 8.10.2 installato dall'action (wrapper non incluso: sandbox senza rete/SDK).
- Firma release solo da variabili d'ambiente / GitHub Secrets.
- Tema scuro di default; chiaro alternativo.
- Hilt, Room, Retrofit, WorkManager, DataStore: rimandati alle fasi in cui servono (evitare dipendenze inutilizzate).
- Dati trasporto: importare il NeTEx in un modello interno (Room, offline). Valutare un convertitore NeTEx→GTFS
  solo se serve a Valhalla/OpenTripPlanner; il routing multimodale è un rischio tecnico da prototipare.
- Mappe (Fase 2): MapLibre Android 13.7.1 + stile vettoriale OpenFreeMap "dark" (https://tiles.openfreemap.org/styles/dark).
  Senza chiave, senza limiti dichiarati, uso commerciale ammesso, attribuzione obbligatoria (la mostra MapLibre).
  OpenFreeMap NON fornisce ricerca né routing. Lo stile "dark" è quello OpenMapTiles non rifinito: l'aspetto è provvisorio.
  Dipendenza da un servizio pubblico gratuito "as-is": a lungo termine valutare l'autogestione dei tile.
- Ricerca (Fase 2): Nominatim PUBBLICO solo per prove personali. Policy: max 1 richiesta/s per l'intera app, niente
  autocompletamento a ogni tasto, User-Agent identificativo, cache. L'app cerca solo su tasto Cerca, con intervallo minimo
  e cache. NON adatto alla distribuzione: serve un Nominatim autogestito (o altro provider) prima di pubblicare.
  L'interfaccia GeocodingProvider permette di sostituirlo.
- Posizione: LocationComponent di MapLibre con motore di default; richiesta permesso solo al tocco di "La mia posizione".
- Permesso posizione in background e notifiche: aggiunti solo nella fase di navigazione (policy Google Play).

## Stato moduli
| Modulo | Stato |
|---|---|
| Progetto Gradle + CI | Scritto, MAI compilato (sandbox senza SDK). La prima run su GitHub è il test. |
| Design system (colori, tema) | Base scritta (colori, tema M3 scuro/chiaro). Tipografia e brand: da fare. |
| Brand (10 nomi, logo, icona) | NON fatto. Icona = segnaposto. Verifica marchi: non possibile in modo legale qui. |
| Modello Departure/DataFreshness + test | Scritto, test non ancora eseguiti. |
| Mappa, GPS, ricerca | Codice scritto (MapLibre, posizione, ricerca Nominatim, 4 test sul parser). MAI compilato né provato su telefono. |
| Routing, navigazione | NON iniziato |
| Import NeTEx ATB, fermate, orari | NON iniziato (fonte individuata) |
| TEB, multimodale, traffico, offline, AI | NON iniziato |
| Backend | NON iniziato |

## Problemi aperti
1. Verificare che la build CI della Fase 2 passi e provare l'app su telefono (mappa visibile? posizione? ricerca?).
2. Chiedere ad ATB: licenza dati, feed real-time, avvisi strutturati.
3. Costi infrastrutturali (tile, Valhalla, Nominatim, AI) da stimare prima di promettere "tutto gratis e illimitato".

## Prossimi passi
1. Far girare la CI sulla Fase 2, correggere gli errori, provare su telefono.
2. Nominatim/tile autogestiti: stimare i costi prima di distribuire l'app.
3. In parallelo: scaricare il NeTEx ATB, ispezionarlo e scrivere l'importer con test su dati reali.
