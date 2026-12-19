# Orbita

CRM SaaS multi-tenant e multi-settore. Il primo modulo è l'**Agenda** per saloni di parrucchieri; altri settori (officine, e-commerce...) arriveranno come moduli.
Analisi funzionale: [Analisi funzionale CRM modulare – Modulo Agenda](https://claude.ai/artifact/JZ7aZqSuhfqCeULexaM6Es).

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
  agenda/        MODULO catalogo, staff, prenotazioni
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
  shared/ui/     componenti riusabili senza stato (es. app-alert)
  layout/        guscio dell'app; un template diverso della fase 4 sarà una cartella accanto
  features/      una cartella per area, caricata in lazy con il suo <feature>.routes.ts:
                 booking, login, agenda, admin, settings
```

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
- Pubbliche senza login: sedi, servizi, operatori e orari liberi, identificazione del cliente e
  prenotazione online (canale diverso da `STAFF`, senza forzatura).

In produzione servono queste variabili:

| Variabile | Uso |
| --- | --- |
| `ORBITA_JWT_SECRET` | segreto di firma dei token, almeno 32 caratteri casuali |
| `ORBITA_SUPERADMIN_EMAIL`, `ORBITA_SUPERADMIN_PASSWORD` | super admin creato al primo avvio, se non ne esiste uno |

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
- Agenda dell'operatore limitata ai propri appuntamenti (`AGENDA_EDIT_OWN`).
- Agenda staff (vista giorno/settimana), configurazione catalogo e matrice competenze in Admin.
- Invio reale delle notifiche: email (SMTP) e bot Telegram.
- Appuntamenti ricorrenti e lista d'attesa lato API.

## Flusso di lavoro

- Il lavoro è diviso in [milestone](https://github.com/jospi96/Orbita/milestones) (fasi 0-6), con un'issue per ogni punto.
- Ogni fase si sviluppa su un branch `fase-N/...` e arriva su `main` con una pull request revisionata.
- La CI (GitHub Actions) compila e testa backend e frontend su ogni PR.
