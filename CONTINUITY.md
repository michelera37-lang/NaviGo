# Documento di continuità — NaviGo

Nome app scelto dall'utente: **NaviGo** (disponibilità del marchio NON verificata). Identificatore tecnico ancora provvisorio (`it.example.navigator`).

Aggiornato a fine Fase 3 (percorsi + guida passo-passo scritti; l'ultima versione compilata e provata dall'utente è la 0.3 con i soli percorsi). Serve a riprendere il lavoro se il contesto della conversazione si perde.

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
- Percorsi (Fase 3): Valhalla pubblico FOSSGIS (https://valhalla1.openstreetmap.de), POST /route, costing auto/pedestrian/bicycle,
  language it-IT, alternates=2, shape polyline6. Policy: max 1 richiesta/s, nessuna garanzia, non per produzione: SOLO PROVE.
  Interfaccia RoutingProvider sostituibile con Valhalla autogestito. Le stime NON includono traffico live (dichiarato in app).
  HTTP 400 è mappato su "nessun percorso": una richiesta malformata per bug apparirebbe allo stesso modo.
- Palette (scelta dall'utente, "Cyber Neon"): sfondo #0B0F19, superficie #131B2E, ciano #00F0FF (azioni, percorso), magenta #FF2A85
  (avvisi/stati: stop, ricalcolo, destinazione), testo #E6EDF7. Derivati miei: #1C2742, #34415F, #93A1BC.
- Icona: anello orbitale sottile + chevron ciano + punto magenta su sfondo notte; versione monocromatica per icone tematiche.
- Navigazione (Fase 3b): NavigationEngine (logica pura, testata) + NavigationService in primo piano (tipo location) che usa
  il GPS di sistema (LocationManager, nessun servizio Google) ogni secondo; voce italiana via TextToSpeech del telefono;
  stato condiviso con la UI tramite NavigationRepository (singleton in memoria). Nessun permesso di posizione in background:
  il servizio parte con l'app visibile. Annunci: lontano (auto 300 m, bici 120, piedi 60) e vicino (60/30/20); fuori percorso dopo
  3 fix oltre soglia (auto 40 m, bici 30, piedi 25, o 2x accuratezza); ricalcolo con pausa di 15 s; arrivo entro 25/15/12 m.
  Tempo residuo = durata del percorso in proporzione alla distanza residua (stima, senza traffico).
- Firma debug: debug.keystore committato, chiave pubblica (password "android"), SOLO per far installare le build di prova
  una sopra l'altra. La release usa i GitHub Secrets. Al primo passaggio alla chiave fissa serve disinstallare la vecchia app.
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
| Calcolo percorsi (auto/piedi/bici, alternative, elenco indicazioni, tratto su mappa) | Codice scritto, 15 test (polilinea, parser, formatter). MAI compilato né provato. |
| Navigazione guidata (banner prossima svolta, voce italiana, ricalcolo, servizio in primo piano, velocità) | Codice scritto, 10 test sul motore. MAI compilato né provato su strada. Non fatto: corsie, limiti di velocità, simulazione di percorso per provare da fermi. |
| Grafica 0.4 (scheda compatta, indicazioni grandi, palette Cyber Neon, nuova icona, nome NaviGo) | Scritto, non provato. |
| Import NeTEx ATB, fermate, orari | NON iniziato (fonte individuata) |
| TEB, multimodale, traffico, offline, AI | NON iniziato |
| Backend | NON iniziato |

## Problemi aperti
1. Verificare la build CI della Fase 3 e provare su telefono: percorso auto/piedi/bici, alternative, elenco indicazioni.
2. Chiedere ad ATB: licenza dati, feed real-time, avvisi strutturati.
3. Costi infrastrutturali (tile, Valhalla, Nominatim, AI) da stimare prima di promettere "tutto gratis e illimitato".

## Prossimi passi
1. Far girare la CI sulla Fase 2, correggere gli errori, provare su telefono.
2. Provare la navigazione a piedi (percorso breve): banner, voce, ricalcolo uscendo dal percorso, schermo bloccato. Su alcuni telefoni il risparmio batteria può fermare il servizio.
3. Nominatim/Valhalla/tile autogestiti: stimare i costi prima di distribuire l'app.
3. In parallelo: scaricare il NeTEx ATB, ispezionarlo e scrivere l'importer con test su dati reali.
