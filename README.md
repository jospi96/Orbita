# Orbita

Gestionale web multi-azienda e modulare. Oggi copre due mestieri: l'**agenda** dei saloni di parrucchieri
e l'**e-commerce** di un'azienda, dal catalogo al negozio online, fino a magazzino, fatture e statistiche.
Ogni azienda vede solo i propri dati e i moduli che ha attivi.

![Statistiche del negozio](docs/screenshots/report.png)

Documenti: [analisi funzionale dell'agenda](https://claude.ai/artifact/JZ7aZqSuhfqCeULexaM6Es),
[decisioni sull'e-commerce](docs/ecommerce/README.md), [ADR 0002](docs/adr/0002-moduli-ecommerce.md),
[deploy su Render](deploy/render.md).

Le schermate mostrano i dati di esempio del profilo `demo` ([avvio in locale](#avvio-in-locale)), con
qualche appuntamento e fattura aggiunti a mano.

## Funzionalità

### Agenda e prenotazioni

- **Agenda**: vista giorno con una colonna per operatore e vista settimana. Dal banco si crea un
  appuntamento, si riconferma, si disdice, si segna chi non si è presentato, si rifiuta entro la finestra
  prevista e si sposta, anche forzando l'orario con il permesso `BOOKING_FORCE`. Chi ha solo
  `AGENDA_EDIT_OWN` vede i propri appuntamenti.
- **Prenota**: il cliente prenota online, senza account, scegliendo servizi, operatore e orario, con i
  colori, il logo e la copertina del salone.
- **Area cliente** (`/prenota/account`): il cliente si registra o entra, vede i suoi appuntamenti, li disdice
  finché il preavviso della sede lo permette, segue gli eventuali ordini e chiede assistenza.
- **Gestione**: servizi divisi in fasi (il colore, per esempio, lascia libero l'operatore durante la posa),
  categorie e competenze, turni e priorità di proposta dello staff, sedi con i loro orari. L'admin del
  salone aggiunge, modifica e chiude da solo le sedi; una sede con appuntamenti futuri non si chiude.
- **Staff**: si aggiunge da Utenti. Con «Lavora in agenda» l'utente nasce già operatore, con sedi,
  competenze e turni uguali agli orari della sede. Chi era in agenda senza account ci resta e si può
  collegare a un utente.

| Agenda del giorno | Prenotazione online |
| --- | --- |
| ![Agenda del giorno](docs/screenshots/agenda.png) | ![Prenotazione online](docs/screenshots/prenota.png) |

### Negozio online

- Vetrina pubblica sotto `/shop` con menu, più lingue e valute, varianti e carrello salvato. Un'azienda
  può avere più insegne, ognuna con i suoi domini.
- **Ricerca con suggerimenti**: dalla seconda lettera propone fino a sei prodotti con foto, marchio e prezzo,
  anche da tastiera. Trova per nome, codice e marchio, anche combinati («seta viva shampoo»).
- Acquisto da ospite o con un account, anche con Google. Chi dello staff usa per sbaglio l'accesso del negozio
  arriva nel gestionale. Spedizione a zone o ritiro in sede.
- Pagamento con carta (Stripe), PayPal, bonifico o alla consegna. Codici sconto e regole automatiche.
- Il cliente segue l'ordine da un link, chiede un reso, scarica la copia della fattura e recensisce i prodotti
  comprati. Può annullare l'ordine da solo entro un'ora, se non è ancora spedito (tempo configurabile).

| Home del negozio | Scheda prodotto con varianti |
| --- | --- |
| ![Home del negozio](docs/screenshots/vetrina.png) | ![Scheda prodotto con varianti](docs/screenshots/prodotto.png) |

![Suggerimenti nella ricerca del negozio](docs/screenshots/ricerca.png)

### Assistenza ai clienti

- Dall'area cliente, nel salone o nel negozio, si apre una richiesta su un ordine, un appuntamento o altro.
- Nelle pagine del negozio e in quella di prenotazione del salone un'icona fissa apre la chat **Domande** e
  segnala le risposte arrivate: scrive anche chi non ha un account, con nome ed email, e ritrova la
  conversazione dal link ricevuto per email.
- Chi ha il permesso `SUPPORT_MANAGE` risponde da **Assistenza**. Il cliente legge la risposta nella sua area
  e la riceve per email; può scrivere ancora o chiudere la richiesta.
- Un assistente automatico può rispondere alle domande standard con sedi, orari, servizi, spedizioni, resi e le
  informazioni scritte in **Assistenza**. Quello che non sa resta allo staff, e il cliente può sempre chiedere
  una persona. Al servizio esterno non arrivano nome ed email. Senza `ORBITA_ASSISTANT_API_KEY` è spento.
  Il pulsante **Prova l'assistente** dice se il servizio risponde o cosa non va.
- Ogni messaggio dei clienti arriva per email agli amministratori dell'azienda, o all'indirizzo scelto in
  **Assistenza**.

### Catalogo e magazzino

- **Catalogo**: prodotti fisici e virtuali, varianti da attributi (taglia, colore), marchi, categorie,
  foto, traduzioni e import da CSV con anteprima. Le estensioni si attivano qui.
- **Magazzino**: giacenze su più magazzini, movimenti al costo medio ponderato, soglie di riordino,
  lotti, scadenze e numeri di serie.
- **Fornitori**: il riordino suggerisce le quantità dalle vendite; gli ordini ai fornitori si scaricano in
  CSV nel formato di ognuno e si caricano anche in più consegne.

| Catalogo prodotti | Giacenze e sotto scorta |
| --- | --- |
| ![Catalogo prodotti](docs/screenshots/catalogo.png) | ![Giacenze e sotto scorta](docs/screenshots/magazzino.png) |

### Ordini e preventivi

- **Ordini**: stati di base più quelli dell'azienda, lista di prelievo, spedizioni in più colli, annulli, resi
  con approvazione e rimborsi totali o parziali. L'ordine si apre a tutta pagina e un pulsante riporta alla
  lista, con i filtri di prima.
- **Preventivi**: prezzo, sconto e spedizione riga per riga, anche per articoli fuori catalogo. Il cliente
  compra dal link che riceve e può chiedere una proroga.

| Elenco ordini | Preventivo con riga libera |
| --- | --- |
| ![Elenco ordini](docs/screenshots/ordini.png) | ![Preventivo con riga libera](docs/screenshots/preventivo.png) |

### Fatture e report

- **Fatturazione**: fatture su richiesta o con partita IVA, note di credito, registro dei corrispettivi,
  IVA per paese, file XML e invio allo SDI tramite estensione (Aruba). Export per il commercialista.
- **Report**: vendite per periodo, prodotto, categoria, marchio, canale e paese; margini; valore del magazzino,
  prodotti fermi, sotto scorta e lotti in scadenza. Ogni report si scarica in Excel o CSV e si può
  ricevere via email ogni giorno, settimana o mese.
- **Registro attività**: chi ha fatto cosa nel back office.

![Fatture](docs/screenshots/fatturazione.png)

### Gestione personale

- **Persone**: schede di dipendenti ed esterni con partita IVA, con ruolo, competenze, responsabile e account.
  Il modulo si attiva in qualsiasi azienda; il settore Consulenza lo ha già attivo.
- **Contratto e costo**: contratto nazionale, livello, paga base, scatti, superminimo e part-time, con lo storico.
  Orbita ne stima il costo orario e a giornata. Serve il permesso `SALARIES_MANAGE`, escluso dal profilo Manager.
- **Contratti nazionali**: Metalmeccanica industria e Commercio già compilati, da correggere o affiancare con
  altri. I minimi hanno una data di decorrenza: un avviso elenca chi è sotto oggi o lo sarà al prossimo aumento.
  Ogni contratto dice ogni quanto matura uno scatto di anzianità, quanti al massimo e l'importo per livello.
- **Ferie e permessi**: ognuno vede il proprio saldo e manda la richiesta, il suo responsabile risponde. Le ore
  maturano ogni mese secondo il contratto; saldo iniziale, giorni di lavoro e chiusure si impostano per azienda.
  Per la malattia si tiene solo il numero di protocollo del certificato.
- **Hardware e licenze**: dall'area personale si chiede un articolo, una licenza o qualcosa descritto a parole. Risponde
  il responsabile; sopra un importo, che si imposta, serve anche chi ha `EQUIPMENT_AUTHORIZE` (l'amministratore).
- **Dotazioni**: una richiesta approvata mette da parte il pezzo in magazzino o, se manca, prepara la bozza d'ordine
  al fornitore. Il magazziniere consegna, con il numero di serie, e ritira; la persona conferma di avere ricevuto.
  Per le licenze si vedono posti liberi e rinnovi vicini. Chi lascia l'azienda compare fra quelli da cui ritirare.
- **Note spese**: dall'area personale si scrivono trasferte e spese, con ricevute e chilometri. Risponde il responsabile;
  chi ha `EXPENSES_MANAGE` segna i rimborsi e decide indennità, chilometri e limiti esenti. Le voci indicate come da
  riaddebitare entrano nella proposta di fattura del cliente, e tutte le spese approvate pesano sui margini.
- **Cedolini** (`PAYROLL_MANAGE`, sezione a parte): dal contratto e dalle presenze del mese al netto, con contributi,
  IRPEF, detrazioni, bonus, addizionali e TFR. Aliquote, scaglioni e soglie hanno una decorrenza e si correggono dalle
  pagine, come le voci di paga e le regole di ogni contratto nazionale. Partono dai valori del 2026. Malattia e
  maternità dividono la paga fra INPS e azienda; tredicesima e quattordicesima hanno un cedolino a parte; dicembre fa
  il conguaglio dell'anno, e l'ultimo mese di chi smette paga ratei, ferie non godute e TFR. Un mese si chiude:
  da lì i cedolini non cambiano più, si pubblicano nell'area personale di ognuno (`PAYSLIPS_OWN`) e si scaricano Libro
  unico e totali per i versamenti. Se poi cambiano ore o contratti, la differenza va nel primo mese aperto. Sono di
  prova, senza valore ufficiale, fino al mese di inizio scelto dall'azienda. F24, UniEmens, CU e 770 non ci sono ancora.
- **Prospetto di paga**: il PDF ha i riquadri usati di solito in Italia (la legge fissa i contenuti, non la grafica):
  azienda, persona, elementi della paga, voci fra trattenute e competenze, ferie e permessi con residuo, maturato e
  goduto, progressivi dell'anno e TFR. Mostra gli scatti maturati e la data del prossimo; se uno scatto è maturato e
  nel contratto della persona non c'è ancora, il cedolino lo segnala e la paga non cambia da sola.
- **Fondi pensione**: i fondi si aggiungono in Cedolini, Fondi pensione (Cometa e Fon.Te. sono già compilati, manca
  l'IBAN) e si scelgono persona per persona nei dati fiscali. Il cedolino trattiene il contributo del dipendente,
  lo toglie dall'imponibile IRPEF fino a 5.300 euro all'anno (contributo dell'azienda compreso) e manda il TFR al
  fondo; il costo dell'azienda comprende il suo contributo e il 10% di solidarietà. Dai mesi chiusi nasce una
  distinta per periodo, in Excel o CSV, con scadenza, causale e stato di invio. Orbita non la spedisce: è una
  tabella generale, non il tracciato di caricamento dei singoli fondi.
- **Presenze**: ore previste, lavorate e assenze di ogni dipendente in un mese, in totale o giorno per giorno, da mandare in
  Excel o CSV a chi fa le paghe. Le ore arrivano da chi le raccoglie (`WorkedHoursSource`); chi non le scrive risulta
  presente come da calendario.

Per questo catalogo e magazzino si aprono anche alle aziende con la sola Gestione personale, senza negozio online.

### Consulenza

- **Offerte**: righe a ore, a giornate, a canone o a corpo, con la persona proposta. Partono via email in PDF con
  un link segreto da cui il cliente accetta o rifiuta senza account; ogni modifica annulla il link finché non la rimandi.
- **Commesse**: nascono dall'offerta accettata, o a mano, con persone assegnate, tariffe, periodo e budget.
- **Clienti**: aziende con dati per la fattura, condizioni di pagamento e referenti.
- **Report**: ore fatturabili, consulenti liberi nelle prossime settimane e, con il permesso sugli stipendi, margini per
  commessa e per consulente. Tutti in Excel o CSV.

Il modulo accende anche Gestione personale, da cui prende le persone. Il permesso `CONSULTING_MANAGE` mostra le
tariffe ma non gli stipendi; il profilo Responsabile di commessa ha `CONSULTING_LEAD`, limitato al suo gruppo.

Ognuno scrive le proprie **ore** in una griglia mensile e le manda al responsabile, che le approva o le rimanda
indietro. Le ore mandate consumano il budget della commessa, con un avviso quando sta per finire.

- **Fatture**: ogni mese una proposta per cliente con ore e giornate approvate, canoni e importi a corpo alla
  consegna. Chi ha `CONSULTING_BILLING` (Contabile, Manager, amministratore) sceglie le righe ed emette la fattura
  elettronica, con scadenza e IBAN. Il lavoro fatturato non si modifica più; una nota di credito per l'intero
  importo lo rimette da fatturare.
- **Conferma delle ore**: se la commessa la chiede, il cliente riceve le ore del mese via email e le conferma da
  un link segreto, senza account. Finché non lo fa non si possono fatturare.
- **IVA**: un'aliquota per azienda, che si può cambiare per il singolo cliente, per esempio estero (natura N2.1).

Mancano le note di credito parziali e le fatture alla pubblica amministrazione.

### Marketing e integrazioni

- **Marketing**: newsletter con iscrizione confermata, promemoria dei carrelli abbandonati e recensioni da approvare.
- **Integrazioni**: [API pubblica e webhook](docs/ecommerce/api-pubblica.md), cataloghi per Google Shopping e Meta,
  inserzioni su eBay e Amazon con giacenze allineate. Ogni azienda attiva solo quello che le serve.

| Newsletter | Marketplace e cataloghi |
| --- | --- |
| ![Newsletter](docs/screenshots/marketing.png) | ![Marketplace e cataloghi](docs/screenshots/integrazioni.png) |

### Piattaforma

- **Impostazioni** (super admin): aspetto con anteprima dal vivo, logo, favicon e copertina; saloni e
  aziende; template di settore; parametri globali; registro attività.
- Due template grafici, Professionale e Classico, con colori, carattere e bordi modificabili.
- **Utenti e profili**: ogni azienda crea e modifica i suoi utenti, sceglie tra i profili predefiniti o ne
  crea di propri scegliendo i permessi; il super admin vede e gestisce tutti gli account
  ([dettagli](#accesso-e-permessi)).

| Aspetto e template | Servizi del salone |
| --- | --- |
| ![Aspetto e template](docs/screenshots/impostazioni.png) | ![Servizi del salone](docs/screenshots/gestione.png) |

### Cosa manca o va ancora provato

- Le email partono solo con un server SMTP configurato; SMS e WhatsApp non hanno ancora un fornitore.
- Da provare con account veri: Stripe, PayPal, Aruba, accesso con Google, un server SMTP, Google Shopping,
  Meta, eBay e Amazon.
- Minimi, ferie e permessi dei contratti nazionali vengono da siti di settore: vanno confrontati con i testi ufficiali.
- I file XML delle fatture non sono stati validati con lo schema ufficiale. Regole IVA e corrispettivi vanno
  confermati con un commercialista.

## Stack

| Parte | Tecnologia |
| --- | --- |
| Backend | Java 21, Spring Boot 4.2, Spring Modulith 2.2, JPA/Hibernate 7, Flyway, MapStruct, springdoc-openapi |
| Database | PostgreSQL 17 (H2 solo nei test) |
| Frontend | Angular 22, web app responsive |

## Struttura

### Backend: moduli e livelli

Ogni package diretto sotto `it.orbita` è un **modulo** Spring Modulith; dentro ogni modulo il codice
è diviso per **livello**:

```
backend/src/main/java/it/orbita/
  shared/        kernel condiviso (modulo "open")
    config/        Clock, auditing JPA, OpenAPI, filtri web, scheduling
    entity/        BaseEntity (id, audit, versione), TenantScopedEntity
    exception/     ErrorCode, OrbitaException e sottoclassi
    tenancy/       TenantContext, filtro del tenant (token o header), resolver Hibernate
    util/          PhoneNumbers, TimeUtils, Strings
    web/           GlobalExceptionHandler (RFC 9457), ApiPaths
  tenant/        CORE  tenant, settore, moduli attivi, sedi e orari
  identity/      CORE  account, appartenenza ai tenant, profili e permessi
  customer/      CORE  clienti finali, consensi, no-show
  notification/  CORE  notifiche programmate dagli eventi dei moduli
  appearance/    CORE  tema per piattaforma e salone, template grafico, immagini caricate
  platform/      CORE  parametri globali e registro delle attività degli amministratori
  agenda/        MODULO catalogo, staff, prenotazioni, agenda dello staff
  extension/     MODULO registro e configurazione delle estensioni (pagamenti, spedizioni...)
  product/       MODULO catalogo prodotti: marchi, attributi, categorie, varianti, import CSV
  inventory/     MODULO magazzino: magazzini, giacenze, movimenti, prenotazioni, fornitori e riordino
  ecommerce/     MODULO vetrina, carrello, checkout, ordini, resi, regole IVA
  helpdesk/      MODULO richieste di assistenza dei clienti e risposte dello staff
  billing/       MODULO fatture, note di credito, corrispettivi, invio allo SDI tramite estensione
  report/        MODULO statistiche, margini, esportazioni CSV ed Excel, invio periodico via email
  workforce/     MODULO gestione personale: persone, contratti nazionali, stipendi, costo del lavoro, assenze
  consulting/    MODULO consulenza: aziende clienti, offerte con risposta dal link, commesse, ore, fatture
  marketing/     MODULO iscritti, newsletter, promemoria dei carrelli abbandonati
  integration/   MODULO API pubblica con chiavi, webhook
  marketplace/   MODULO cataloghi per Google e Meta, inserzioni su eBay e Amazon
  demo/          dati di esempio (solo profilo "demo")
```

Livelli di ogni modulo:

| Package | Contenuto | Regole |
| --- | --- | --- |
| `entity` | entità JPA e invarianti di dominio | non dipende da dto, service, controller |
| `dao` | repository Spring Data | usato solo da `service.impl` |
| `service` | interfacce dei servizi (API del modulo) | solo interfacce |
| `service.impl` | implementazioni `@Service`, transazioni | package-private, `*ServiceImpl` |
| `controller` | endpoint REST sotto `/api/v1` | usa solo service e DTO |
| `dto` | `record` di richiesta/risposta con Bean Validation | non espone entità |
| `mapper` | conversioni entità → DTO con MapStruct | interno al modulo |
| `model` | enum e tipi condivisi da entità e DTO | |
| `event` | eventi pubblicati agli altri moduli | |
| `listener`, `scheduler`, `config` | reazioni a eventi, job, configurazione | delegano ai service |

Tra moduli si usano solo i package esposti come `@NamedInterface` (`service`, `dto`, `model`, `event`).
Le regole sono verificate dai test: `ModularityTests` (confini tra moduli) e
`LayeredArchitectureTest` (ArchUnit, livelli dentro i moduli).

### Pronto per i microservizi

Orbita resta un monolite modulare, ma ogni modulo si può estrarre in un servizio
([ADR 0001](docs/adr/0001-monolite-modulare.md)):

- **dati:** nessuna foreign key tra tabelle di moduli diversi, solo colonne UUID (`ModuleDataBoundariesTest`);
- **eventi:** record con `tenantId`, solo tipi di valore e canale broker dichiarato con
  `@Externalized` (`IntegrationEventContractTest`). Oggi viaggiano in memoria e sono salvati nel
  registro JDBC di Spring Modulith; per pubblicarli su Kafka o RabbitMQ basta aggiungere
  `spring-modulith-events-kafka` o `-amqp`.

### Errori API

Tutti gli errori seguono RFC 9457 (Problem Details) con un `code` stabile, per esempio:

```json
{ "type": "urn:orbita:problem:agenda-slot-not-available", "status": 409,
  "code": "AGENDA_SLOT_NOT_AVAILABLE", "detail": "Orario non disponibile", "timestamp": "..." }
```

Gli errori di validazione aggiungono `errors: [{ field, message }]`.

### Frontend

```
frontend/src/app/
  core/          servizi unici dell'app
    api/         API_BASE e client generato dall'OpenAPI (generated/, da non modificare a mano)
    auth/        sessione, interceptor del token, guard
    tenant/      salone corrente e header X-Tenant-ID
    errors/      messaggi dai Problem Details del backend
    theme/       tema corrente applicato come variabili CSS, font e favicon
  shared/        componenti e funzioni riusabili (app-alert, app-modal, app-icon, giorni della settimana)
  layout/        template grafici: registro, host e una cartella per template (professionale/, classico/)
  features/      una cartella per area, caricata in lazy con il suo <feature>.routes.ts:
                 booking, login, agenda, salon-admin, settings, catalog, inventory,
                 storefront, billing, reports, users, personnel, account, shop (negozio pubblico)
```

#### Tema e template

Il backend salva un tema per la piattaforma e, se serve, uno per ogni salone (altrimenti il salone
eredita quello della piattaforma). `GET /api/v1/appearance` restituisce il tema in uso; `ThemeService`
lo applica come variabili CSS (`--color-primary`, `--color-surface`, `--font-family`, `--radius`...)
e i componenti usano solo quelle.

I template sono due: **Professionale** (predefinito, menu laterale) e **Classico** (barra in alto).
Il template decide la forma dell'interfaccia: layout e stile dei componenti condivisi. Per
aggiungerne uno: un valore nuovo in `UiTemplate` (backend), una cartella in `layout/` con il suo
componente di layout, una voce in `layout/template.registry.ts` e un foglio in
`src/styles/templates/` sotto `[data-template='codice']`. Le feature non cambiano.

Le pagine importano con gli alias `@core/`, `@shared/`, `@layout/`, `@features/`. Una feature non
importa da un'altra: quello che serve a più feature va in `core` o `shared`.

#### Client API generato

Il contratto delle API sta in `frontend/openapi/orbita-api.json`. Il test backend
`OpenApiContractTest` fallisce se il file non corrisponde più ai controller, e la CI del frontend
fallisce se il client generato non corrisponde al file. Dopo una modifica alle API:

```powershell
cd backend; .\mvnw.cmd test -Dtest=OpenApiContractTest "-Dorbita.openapi.write=true"
cd ..\frontend; npm run api:generate
```

Nei record di risposta ogni campo è obbligatorio, salvo quelli marcati `@Nullable` (JSpecify), che
nel client diventano `tipo | null`.

## Avvio in locale

Requisiti: JDK 21, Node 22+, Docker.

```powershell
docker compose up -d
```

```powershell
cd backend; .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
```

```powershell
cd frontend; npm start
```

Apri http://localhost:4200 e accedi con uno degli account demo:

| Account | Password | Ruolo |
| --- | --- | --- |
| `superadmin@orbita.local` | `Orbita-2026!` | super admin della piattaforma |
| `admin@salone-demo.it` | `Demo-admin-2026` | amministratore del Salone Demo |
| `anna@salone-demo.it` | `Demo-staff-2026` | operatrice del Salone Demo |
| `admin@negozio-demo.it` | `Demo-admin-2026` | amministratore del Negozio Demo (e-commerce) |
| `admin@consulenza-demo.it` | `Demo-admin-2026` | amministratore della Consulenza Demo (gestione personale, offerte e commesse) |
| `elena@consulenza-demo.it` | `Demo-staff-2026` | responsabile di commessa della Consulenza Demo |
| `davide@consulenza-demo.it` | `Demo-staff-2026` | consulente della Consulenza Demo |
| `paola@consulenza-demo.it` | `Demo-staff-2026` | contabile della Consulenza Demo |
| `marco@consulenza-demo.it` | `Demo-staff-2026` | magazziniere della Consulenza Demo (consegna hardware e licenze) |
| `giulia@clienti-demo.example` | `Demo-cliente-2026` | cliente del Salone Demo e del Negozio Demo, dalle pagine per i clienti |

Dopo il login dello staff la pagina **Prenota** usa il salone dell'account. Un cliente senza
account apre la prenotazione con il link del salone: `http://localhost:4200/prenota?salone=<id>`.

Le API sono sotto `/api/v1`. Con `ORBITA_API_DOCS=true` la documentazione è su
http://localhost:8080/swagger-ui.html; di base è spenta, così sul sito pubblicato non la vede chiunque.

Senza Docker: `backend\\run-local.cmd` avvia PostgreSQL embedded e i dati demo.

## Accesso e permessi

- Lo staff entra con email e password su `POST /api/v1/auth/login` e riceve un token di accesso
  (JWT, 15 minuti) e un refresh token (30 giorni). Ogni rinnovo su `/auth/refresh` invalida il
  refresh token usato; se ne arriva uno già usato, il backend revoca tutte le sessioni dell'utente.
- I clienti hanno account separati dallo staff, uno per azienda, validi sia nel negozio sia nel salone. Le API
  di `/shop` e `/customer-area` non portano mai il token dello staff. Chi
  scrive credenziali dello staff nell'accesso del negozio finisce nel gestionale.
- Il salone arriva dal token. Il super admin sceglie il salone con l'header `X-Tenant-ID`; le
  chiamate anonime della prenotazione online devono indicarlo, altrimenti ricevono 400.
- Un profilo è un insieme di permessi (`Permission`). Quelli predefiniti stanno in `SystemRole` e sono uguali
  ovunque; quelli personalizzati (`AccessProfile`) appartengono all'azienda. Un utente può averne più d'uno.
  I controller controllano i permessi con `@PreAuthorize`; `PreAuthorizeAuthoritiesTest` fallisce se un
  permesso è scritto male o se un permesso proposto nei profili non è controllato da nessuna API.
- Utenti e profili si gestiscono con `USERS_MANAGE`, ma nessuno può dare permessi che non ha, toccare chi ne
  ha di più o cambiare i propri profili. L'ultimo amministratore attivo non si può togliere.
- L'account è unico per tutta la piattaforma. Se una persona lavora in più aziende, ciascuna decide solo i
  profili e l'accesso da sé: email e password le cambiano la persona o il super admin.
- Un cambio di profilo o una sospensione vale dal rinnovo del token, quindi entro 15 minuti.
- Mettere un utente in agenda (`/api/v1/agenda/staff-members`) richiede `USERS_MANAGE` e `STAFF_MANAGE`; le
  sedi richiedono `LOCATIONS_CONFIGURE`. Chi viene rimosso dagli utenti esce anche dall'agenda; se ha
  appuntamenti futuri ci resta per poterli spostare, ma non è più prenotabile online.
- Con la sola "propria agenda" (`AGENDA_EDIT_OWN`) si lavora solo sugli appuntamenti dell'operatore
  collegato all'account, anche chiamando direttamente le API.
- Pubbliche senza login: sedi, servizi, operatori e orari liberi, identificazione del cliente,
  prenotazione online (canale diverso da `STAFF`, senza forzatura), tema in uso e immagini.
- Solo super admin: `/api/v1/platform/**` (saloni, sospensione, moduli attivi) e `/api/v1/admin/**`
  (aspetto, template di settore, parametri globali, registro attività). Un salone sospeso riceve
  403 `TENANT_SUSPENDED` su tutte le chiamate tranne quelle del super admin.
- Password salvate con bcrypt. Dopo 5 login sbagliati in 15 minuti per la stessa email, o 20 dallo
  stesso IP, il login risponde 429 `IDENTITY_TOO_MANY_LOGIN_ATTEMPTS` finché i tentativi non escono
  dalla finestra (`orbita.security.login`). Il conteggio è in memoria: vale per una sola istanza.
- Le credenziali viaggiano in chiaro nel corpo della richiesta, come in ogni login web: le protegge
  l'HTTPS. Le richieste di login e di creazione utente non stampano la password nei log.

## Configurazione

In produzione servono queste variabili:

| Variabile | Uso |
| --- | --- |
| `ORBITA_JWT_SECRET` | segreto di firma dei token, almeno 32 caratteri casuali |
| `ORBITA_SUPERADMIN_EMAIL`, `ORBITA_SUPERADMIN_PASSWORD` | super admin creato al primo avvio, se non ne esiste uno |
| `ORBITA_SMTP_HOST`, `ORBITA_SMTP_PORT`, `ORBITA_SMTP_USERNAME`, `ORBITA_SMTP_PASSWORD` | server di posta per le email ai clienti del negozio (porta predefinita 587 con STARTTLS); senza host le email si scrivono solo nel log |
| `ORBITA_MAIL_FROM` | mittente delle email, obbligatorio se c'è il server di posta |
| `ORBITA_SHOP_BASE_URL` | indirizzo dell'app per i link nelle email delle offerte, delle ore da confermare e dei negozi senza un dominio proprio |
| `ORBITA_ASSISTANT_API_KEY` | chiave del servizio che dà le risposte automatiche nella chat; senza, risponde solo lo staff |
| `ORBITA_ASSISTANT_BASE_URL`, `ORBITA_ASSISTANT_MODEL` | altro servizio compatibile con l'API di OpenAI (predefiniti: Groq e `openai/gpt-oss-20b`) |
| `ORBITA_REQUIRE_HTTPS` | `true` in produzione: le richieste HTTP vengono rimandate su HTTPS (con HSTS) |
| `SERVER_FORWARD_HEADERS_STRATEGY` | `native` dietro un proxy che termina TLS, per riconoscere HTTPS e l'IP del client |
| `ORBITA_MEDIA_DIR` | cartella delle immagini caricate (predefinita `.local-media`); PNG, JPEG, WebP e ICO per la favicon, massimo 2 MB |

## Docker e deploy

Il `Dockerfile` nella radice crea un'immagine unica: il backend serve anche il frontend compilato,
sullo stesso indirizzo delle API. `docker compose --profile app up --build` la prova in locale
(http://localhost:8080, dati demo). Il deploy su Render usa il Blueprint `render.yaml`: guida in
[deploy/render.md](deploy/render.md).

## Test e qualità

```powershell
cd backend; .\mvnw.cmd verify
```

`verify` esegue Checkstyle, test (unitari, controller, repository, integrazione, architettura),
controllo della formattazione e copertura minima (JaCoCo, 75% delle righe).
Per formattare il codice prima del commit:

```powershell
cd backend; .\mvnw.cmd spotless:apply
```

```powershell
cd frontend; npm run lint; npm run format:check; npm test
```

`npm run format` sistema la formattazione (Prettier).

## Prossimi passi

- Accesso dei clienti con OTP sul telefono, per disdire e riconfermare da soli.
- Archiviazione delle immagini su storage a oggetti (S3 o compatibile) dietro `MediaStorage`.
- Invio reale delle notifiche su SMS, WhatsApp e Telegram.
- Appuntamenti ricorrenti e lista d'attesa lato API.

## Flusso di lavoro

- Il lavoro è diviso in [milestone](https://github.com/jospi96/Orbita/milestones) (fasi 0-6), con un'issue per ogni punto.
- Ogni fase si sviluppa su un branch `fase-N/...` e arriva su `main` con una pull request revisionata.
- La CI (GitHub Actions) compila e testa backend e frontend su ogni PR.
