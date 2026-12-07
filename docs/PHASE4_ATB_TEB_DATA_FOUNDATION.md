# Fase 4 — Fondazione dati ATB / TEB

## Scopo
Preparare l'importazione ripetibile dei dati statici di trasporto dal National Access Point (NAP) italiano, mantenendo ATB e TEB come operatori distinti. Questa fase non dichiara ancora disponibili partenze in tempo reale.

## Fonti NAP verificate
Il catalogo pubblico NAP espone dataset NeTEx Profilo Italiano (Lombardia), livello 1, distribuiti come gz:xml:
- **ATB**: IT-ITC4-ATB_45. Dataset descritto per il servizio urbano nel comune di Bergamo; include fermate/nodi di accesso, calendario operativo, rete/linee, orari e operatori.
- **TEB**: IT-ITC4-TEB_288. Dataset distinto per il servizio tramviario urbano ed extraurbano di Bergamo.
- **Bergamo Trasporti Sud**: dataset distinto; non è ATB né TEB e non va fuso automaticamente con la rete urbana ATB.

Fonti:
- https://www.cciss.it/nap/mmtis/public/en/catalog/Dataset/5486
- https://www.cciss.it/nap/mmtis/public/catalog/Dataset/5486
- https://www.cciss.it/nap/mmtis/public/catalog/Document

## Cosa è verificato e cosa no
Verificato nel catalogo pubblico: esistenza e tipologia dei dataset ATB e TEB, profilo NeTEx livello 1, formato gz:xml e categorie informative dichiarate.

Da verificare prima di importare o redistribuire:
1. Scaricare le risorse correnti dai link “Valid asset” del catalogo, non riutilizzare ID asset annotati in vecchi appunti senza ricontrollarli.
2. Ispezionare XML effettivo, namespace, dimensioni, checksum, date di validità e identificativi operatore.
3. Leggere licenza/termini specifici associati a ciascuna risorsa e condizioni di riutilizzo.
4. Validare il contenuto contro gli XSD del Profilo Italiano NeTEx livello 1.
5. Confrontare campioni di linee, fermate, calendari e corse con gli orari ufficiali ATB/TEB in vigore.

Le API NAP avanzate non vanno considerate automaticamente pubbliche: la documentazione pubblicata descrive API batch/GraphQL e precisa che alcune API richiedono credenziali/abilitazione. Usare soltanto endpoint pubblici documentati o credenziali formalmente rilasciate.

## Architettura import prevista
1. **Acquisition**: download HTTPS dei soli snapshot pubblicati nel catalogo NAP; timeout, retry limitati, dimensione massima, checksum e audit log.
2. **Validation**: gzip integrity, XML well-formedness, schema NeTEx e controllo di date/ID/operatori.
3. **Normalization**: modello interno versionato: Operator, StopPlace, Quay, Line, Route, ServiceJourney, TimetabledPassingTime, OperatingPeriod e CalendarException.
4. **Publication**: import transazionale; il dataset attivo resta disponibile se il nuovo snapshot fallisce.
5. **Freshness**: registrare source URL, retrievedAt, source validity, checksum, import status e dataset version.
6. **Client sync**: distribuire solo dati validati; cache locale con validità esplicita.

## Regole di prodotto
- Orari da NeTEx sono **programmati**, non real-time.
- Nessuna posizione veicolo va mostrata senza Vehicle Monitoring/GTFS-RT/SIRI autorizzato.
- Una prossima partenza calcolata dalla tabella è una previsione da orario programmato.
- Corse scolastiche, eccezioni calendario e validità devono essere applicate prima di esporre partenze.
- ATB e TEB restano operatori distinti anche quando condividono fermate/interscambi.
- Il dataset non viene incorporato nell'APK finché la licenza non è stata verificata.

## Criteri di accettazione della prossima iterazione
- [ ] Scaricare e archiviare snapshot correnti ATB e TEB.
- [ ] Confermare licenza/riuso.
- [ ] Validare XML e XSD.
- [ ] Estrarre conteggi e campioni di fermate, linee, calendari e corse.
- [ ] Scrivere test di regressione su fixture reali redistribuibili.
- [ ] Implementare importer idempotente e transazionale.
- [ ] Confrontare partenze campione con fonte ufficiale.
