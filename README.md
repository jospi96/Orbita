# Orbita

CRM SaaS multi-tenant e multi-settore. Il primo modulo è l'**Agenda** per saloni di parrucchieri; altri settori (officine, e-commerce...) arriveranno come moduli.
Analisi funzionale: [Analisi funzionale CRM modulare – Modulo Agenda](https://claude.ai/artifact/JZ7aZqSuhfqCeULexaM6Es).

## Stack

| Parte | Tecnologia |
| --- | --- |
| Backend | Java 21, Spring Boot 4.2, Spring Modulith 2.2, JPA/Hibernate 7, Flyway |
| Database | PostgreSQL 17 (H2 solo nei test) |
| Frontend | Angular 22, web app responsive |

## Struttura

```
backend/src/main/java/it/crm/
  shared/        kernel condiviso: multi-tenancy (tenant_id + Hibernate @TenantId), errori API
  tenant/        CORE  tenant, settore, moduli attivi, sedi e orari
  identity/      CORE  account, appartenenza ai tenant, ruoli multipli, permessi
  customer/      CORE  clienti finali, consensi, no-show e blocco prenotazioni online
  notification/  CORE  notifiche programmate (email, Telegram, WhatsApp) dagli eventi dei moduli
  agenda/        MODULO catalogo (categorie, competenze, servizi a fasi), staff, prenotazioni
  demo/          dati di esempio (solo profilo "demo")
frontend/src/app/
  core/          tenant, interceptor HTTP, modelli API
  features/      booking (prenotazione cliente), agenda (staff), admin
```

Ogni package sotto `it.crm` è un modulo Spring Modulith. `ModularityTests` fallisce se un modulo usa
classi interne di un altro o se nascono dipendenze circolari. I moduli comunicano con eventi
(`AppointmentBooked`, `AppointmentCancelled`, ...).

### Glossario codice ↔ analisi

| Codice | Analisi |
| --- | --- |
| `Tenant` / `Location` | Tenant / Sede |
| `StaffCategory` / `Skill` | Categoria operatore / Competenza |
| `ServiceOffering` / `ServicePhase` | Servizio / Fase |
| `Operator`, `WorkShift`, `Absence` | Operatore, Turno, Assenza |
| `Appointment`, `AppointmentLine` | Appuntamento, Riga appuntamento |
| `BookingRules` | Regole di prenotazione |
| `WaitingListEntry` | Lista d'attesa |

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

Apri http://localhost:4200, vai su **Admin** e scegli "Salone Demo" come tenant, poi su **Prenota**.

Le API richiedono l'header `X-Tenant-ID` (provvisorio, finché non c'è l'autenticazione).

## Test

```powershell
cd backend; .\mvnw.cmd test
```

```powershell
cd frontend; npx ng test --watch=false
```

## Prossimi passi

- Autenticazione: staff (email/password) e clienti (OTP su telefono), tenant dal token.
- Controllo permessi sulle API (`Permission`).
- Agenda staff (vista giorno/settimana), configurazione catalogo e matrice competenze in Admin.
- Invio reale delle notifiche: email (SMTP) e bot Telegram.
- Appuntamenti ricorrenti e lista d'attesa lato API.

## Flusso di lavoro

- Il lavoro è diviso in [milestone](https://github.com/jospi96/Orbita/milestones) (fasi 0-6), con un'issue per ogni punto.
- Ogni fase si sviluppa su un branch `fase-N/...` e arriva su `main` con una pull request revisionata.
- La CI (GitHub Actions) compila e testa backend e frontend su ogni PR.
