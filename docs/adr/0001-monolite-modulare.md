# ADR 0001 - Monolite modulare, pronto per estrarre servizi

- **Stato:** accettata
- **Data:** 19 dicembre 2026
- **Decisa da:** Josuè

## Contesto

Orbita è un CRM SaaS multi-tenant e multi-settore. I moduli (`tenant`, `identity`, `customer`, `agenda`, `notification`) sono già separati con Spring Modulith: si parlano solo tramite service, DTO ed eventi esposti, e la build fallisce se un modulo usa le classi interne di un altro.

Ci siamo chiesti se passare subito a un'architettura a microservizi.

## Decisione

Restiamo un **monolite modulare**: un solo deploy e un solo database. Prepariamo però ogni modulo a diventare un servizio separato, quando ci sarà un motivo concreto per farlo.

Regole che lo rendono possibile, tutte verificate dai test:

1. **Confini del codice.** Un modulo usa di un altro solo i package `@NamedInterface` (`service`, `dto`, `event`, `model`). Controllato da `ModularityTests` e `LayeredArchitectureTest`.
2. **Confini dei dati.** Ogni tabella appartiene al modulo della sua entità. Nessuna foreign key e nessuna join JPA punta a una tabella di un altro modulo: i riferimenti esterni sono colonne UUID e l'integrità la garantiscono i service (per esempio l'agenda verifica il cliente tramite `CustomerService`). La migrazione `V4` ha tolto le foreign key esistenti tra moduli. Controllato da `ModuleDataBoundariesTest`, che fallisce anche se una tabella non ha un'entità che la colleghi a un modulo.
3. **Eventi come contratto.** Gli eventi tra moduli sono record immutabili nel package `event` del modulo che li pubblica. Portano sempre `tenantId` e contengono solo tipi di valore (UUID, date, stringhe, numeri, enum dei package `model`), mai entità. Ognuno dichiara il canale broker con `@Externalized("orbita.<modulo>.<evento>::#{tenantId()}")`: la chiave per tenant mantiene l'ordine degli eventi di uno stesso salone. Controllato da `IntegrationEventContractTest`, che fa anche un giro JSON di ogni evento.
4. **Eventi affidabili.** Gli eventi sono salvati nel registro JDBC di Spring Modulith (`event_publication`) nella stessa transazione del dato, e ripubblicati al riavvio se un listener non li ha completati.
5. **Evoluzione degli eventi.** Si possono solo aggiungere campi, e un campo nuovo deve accettare il valore nullo. Un cambiamento incompatibile richiede un evento nuovo (per esempio `AppointmentBookedV2`) pubblicato accanto al vecchio finché serve.

## Conseguenze

**Vantaggi:** un solo deploy, transazioni locali, sviluppo e debug semplici, costi di hosting bassi. Estrarre un modulo diventa un lavoro meccanico: si copia il modulo, si sposta il suo gruppo di tabelle, si aggiunge `spring-modulith-events-kafka` (o `-amqp`) e chi ascolta riceve gli stessi eventi dal broker.

**Costi:** l'integrità dei riferimenti tra moduli non è più garantita dal database. Un cliente o una sede cancellati potrebbero lasciare riferimenti orfani: quando introdurremo la cancellazione dovremo gestirla con eventi (per esempio `CustomerDeleted`) e non con `on delete cascade`.

## Quando rivedere la decisione

Estraiamo un modulo in un servizio quando almeno una di queste condizioni è vera:

- deve scalare in modo diverso dagli altri (il candidato più probabile è `notification`, con invii e scheduler);
- ha un ciclo di rilascio o un team suo (per esempio un futuro modulo di settore);
- un suo guasto non deve fermare il resto (per esempio un provider SMS o WhatsApp lento non deve bloccare le prenotazioni).

Passo intermedio possibile prima dell'estrazione: uno schema PostgreSQL per ogni modulo, con le tabelle già divise per il punto 2.
