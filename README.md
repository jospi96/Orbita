# Orbita

CRM SaaS multi-tenant e multi-settore. Il primo modulo è l'**Agenda** per saloni di parrucchieri; altri settori (officine, e-commerce...) arriveranno come moduli.
Analisi funzionale: [Analisi funzionale CRM modulare – Modulo Agenda](https://claude.ai/artifact/JZ7aZqSuhfqCeULexaM6Es).
E-commerce: [decisioni funzionali](docs/ecommerce/README.md) e [ADR 0002](docs/adr/0002-moduli-ecommerce.md).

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
  identity/      CORE  account, appartenenza ai tenant, ruoli e permessi (service in fase 2)
  customer/      CORE  clienti finali, consensi, no-show
  notification/  CORE  notifiche programmate dagli eventi dei moduli
  appearance/    CORE  tema per piattaforma e salone, template grafico, immagini caricate
  platform/      CORE  parametri globali e registro delle attività degli amministratori
  agenda/        MODULO catalogo, staff, prenotazioni, agenda dello staff
  extension/     MODULO registro e configurazione delle estensioni (pagamenti, spedizioni...)
  product/       MODULO catalogo prodotti: marchi, attributi, categorie, varianti, import CSV
  inventory/     MODULO magazzino: magazzini, giacenze, movimenti, prenotazioni, fornitori e riordino
  ecommerce/     MODULO vetrina, carrello, checkout, ordini, resi, account cliente, regole IVA
  billing/       MODULO fatture, note di credito, corrispettivi, invio allo SDI tramite estensione
  report/        MODULO statistiche, margini, esportazioni CSV ed Excel, invio periodico via email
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
                 booking, login, agenda, salon-admin, settings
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

Dopo il login dello staff la pagina **Prenota** usa il salone dell'account. Un cliente senza
account apre la prenotazione con il link del salone: `http://localhost:4200/prenota?salone=<id>`.

Le API sono sotto `/api/v1`. Documentazione: http://localhost:8080/swagger-ui.html

Senza Docker: `backend\\run-local.cmd` avvia PostgreSQL embedded e i dati demo.

## Accesso e permessi

- Lo staff entra con email e password su `POST /api/v1/auth/login` e riceve un token di accesso
  (JWT, 15 minuti) e un refresh token (30 giorni). Ogni rinnovo su `/auth/refresh` invalida il
  refresh token usato; se ne arriva uno già usato, il backend revoca tutte le sessioni dell'utente.
- Il salone arriva dal token. Il super admin sceglie il salone con l'header `X-Tenant-ID`; le
  chiamate anonime della prenotazione online devono indicarlo, altrimenti ricevono 400.
- I ruoli (`ADMIN`, `MANAGER`, `OPERATOR`) sono insiemi di permessi (`Permission`). I controller li
  controllano con `@PreAuthorize`; `PreAuthorizeAuthoritiesTest` fallisce se un permesso è scritto male.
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

## Pagine

- **Prenota**: prenotazione online con i colori, il logo e la copertina del salone.
- **Agenda**: vista giorno con una colonna per operatore e vista settimana; nuovo appuntamento dal
  banco (canale `STAFF`), riconferma, disdetta, non presentato, rifiuto entro la finestra e
  spostamento, anche forzato con `BOOKING_FORCE`. Chi ha solo `AGENDA_EDIT_OWN` vede i propri.
- **Gestione**: servizi con le fasi, categorie e competenze, staff (priorità di proposta, colore,
  account collegato, matrice delle competenze, turni) e orari delle sedi.
- **Impostazioni** (super admin): aspetto con anteprima dal vivo e caricamento di logo, favicon e
  copertina; saloni; template di settore; parametri globali; registro attività.

In produzione servono queste variabili:

| Variabile | Uso |
| --- | --- |
| `ORBITA_JWT_SECRET` | segreto di firma dei token, almeno 32 caratteri casuali |
| `ORBITA_SUPERADMIN_EMAIL`, `ORBITA_SUPERADMIN_PASSWORD` | super admin creato al primo avvio, se non ne esiste uno |
| `ORBITA_SMTP_HOST`, `ORBITA_SMTP_PORT`, `ORBITA_SMTP_USERNAME`, `ORBITA_SMTP_PASSWORD` | server di posta per le email ai clienti del negozio (porta predefinita 587 con STARTTLS); senza host le email si scrivono solo nel log |
| `ORBITA_MAIL_FROM` | mittente delle email, obbligatorio se c'è il server di posta |
| `ORBITA_SHOP_BASE_URL` | indirizzo dell'app per i link nelle email dei negozi senza un dominio proprio |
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
- Invio reale delle notifiche: email (SMTP) e bot Telegram.
- Appuntamenti ricorrenti e lista d'attesa lato API.

## Flusso di lavoro

- Il lavoro è diviso in [milestone](https://github.com/jospi96/Orbita/milestones) (fasi 0-6), con un'issue per ogni punto.
- Ogni fase si sviluppa su un branch `fase-N/...` e arriva su `main` con una pull request revisionata.
- La CI (GitHub Actions) compila e testa backend e frontend su ogni PR.
