# Deploy su Render

Orbita va su Render come **un solo servizio Docker**: il `Dockerfile` nella radice compila il
frontend Angular, lo mette dentro il jar di Spring Boot (`classpath:/static`) e avvia il backend.
Frontend e API rispondono dallo stesso indirizzo (`https://<servizio>.onrender.com` e
`https://<servizio>.onrender.com/api/v1`), quindi niente CORS e niente secondo servizio.

Il file `render.yaml` (Blueprint) crea:

| Risorsa | Tipo | Piano |
| --- | --- | --- |
| `orbita` | Web service, runtime Docker, regione Frankfurt | `free` |
| `orbita-db` | PostgreSQL 17, database `crm`, utente `crm` | `free` |

## Primo deploy

1. Accedi a [Render](https://dashboard.render.com) e collega il tuo account GitHub, con accesso al
   repository `orbita`.
2. **New > Blueprint**, scegli il repository e il branch `deploy`. Render legge `render.yaml`.
3. Render chiede i valori marcati `sync: false`:
   - `ORBITA_SUPERADMIN_EMAIL`: email del super admin creato al primo avvio;
   - `ORBITA_SUPERADMIN_PASSWORD`: la sua password (lunga e unica).
4. **Apply**. Render crea il database, costruisce l'immagine (5-10 minuti la prima volta) e avvia
   il servizio. Il deploy è pronto quando `/actuator/health` risponde `UP`.
5. Apri `https://orbita-xxxx.onrender.com` ed entra con il super admin.

## Rilasciare una nuova versione

Render segue solo il branch **`deploy`** (`branch: deploy` in `render.yaml`): il lavoro arriva su
`main` come sempre e va online solo quando si porta su `deploy`, con una pull request
`main` → `deploy` (la CI gira anche lì). Ogni push su `deploy` rifà il deploy da solo
(Auto-Deploy); per fermarlo: *Settings > Auto-Deploy*.

## Variabili d'ambiente

Le imposta il Blueprint; si cambiano da *orbita > Environment*.

| Variabile | Valore | Note |
| --- | --- | --- |
| `DATABASE_URL` | dal database `orbita-db` | l'avvio del container la traduce in `DB_URL`, `DB_USER`, `DB_PASSWORD` |
| `ORBITA_JWT_SECRET` | generato da Render | 256 bit casuali; se lo cambi, tutti devono rifare il login |
| `ORBITA_SUPERADMIN_EMAIL` / `_PASSWORD` | dalla dashboard | usati solo se non esiste ancora un super admin |
| `ORBITA_REQUIRE_HTTPS` | `false` | Render fa già il redirect da HTTP a HTTPS |
| `SERVER_FORWARD_HEADERS_STRATEGY` | `framework` | IP reale del client dietro il proxy di Render |
| `ORBITA_SMTP_HOST`, `_PORT`, `_USERNAME`, `_PASSWORD`, `ORBITA_MAIL_FROM` | da aggiungere a mano | email ai clienti del negozio; senza host si scrivono solo nel log |
| `ORBITA_SHOP_BASE_URL` | da aggiungere a mano | es. `https://orbita.onrender.com`: serve ai link nelle email delle offerte e dei negozi senza un dominio proprio |
| `ORBITA_ASSISTANT_API_KEY` | da aggiungere a mano | chiave creata su [console.groq.com/keys](https://console.groq.com/keys): accende le risposte automatiche della chat Domande |
| `ORBITA_ASSISTANT_BASE_URL`, `ORBITA_ASSISTANT_MODEL` | da aggiungere solo per un'IA diversa da Groq | servizio compatibile con l'API di OpenAI, es. `https://openrouter.ai/api/v1`; il collegamento si prova dalla pagina Assistenza |
| `PORT` | impostata da Render | il container ascolta su quella porta (8080 in locale) |

Nessun segreto sta nel repository.

## Dati di prova (facoltativi)

Di base il servizio parte vuoto: c'è solo il super admin. Per avere il Salone Demo e il Negozio Demo
(servizi, staff, appuntamenti, vetrina, sconti e spedizioni) e il pacchetto di articoli del negozio
(19 articoli tra cura dei capelli, strumenti, accessori e abbigliamento, 6 fornitori con listini e
tempi di consegna, giacenze su 3 magazzini, articoli sotto soglia da riordinare, un ordine al
fornitore inviato e uno in bozza) aggiungi in *Environment*:

| Variabile | Valore |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `demo` |

e rifai il deploy. I dati si creano solo se nel database non c'è ancora nessun salone; ai riavvii
successivi non vengono duplicati. Il segreto JWT e il super admin restano quelli delle variabili di
Render. Attenzione: il profilo crea gli account demo del README (`admin@salone-demo.it`,
`anna@salone-demo.it`, `admin@negozio-demo.it`, `admin@consulenza-demo.it`) con password scritte nel repository, e l'indirizzo
è pubblico. Va bene per una prova o una presentazione, non con dati veri: in quel caso ricrea il
database senza il profilo.

## Limiti del piano gratuito

- Il web service si **spegne dopo 15 minuti** senza richieste; la prima richiesta dopo la pausa
  aspetta circa un minuto mentre il servizio riparte.
- 512 MB di RAM: è il minimo per Orbita. La JVM è tarata per starci (`JAVA_OPTS` nel `Dockerfile`:
  heap al 35%, metaspace e cache del codice limitate, 40 thread per le richieste); sotto carico, in
  prova, resta intorno ai 450 MB. Se Render riavvia il servizio per memoria esaurita, passa a un
  piano con più memoria (`standard`, 2 GB).
- Il piano gratuito **blocca le porte SMTP** 25, 465 e 587: le email ai clienti richiedono un piano a
  pagamento oppure un fornitore che accetta la posta su un'altra porta (per esempio la 2525).
- Il database gratuito **scade dopo 30 giorni** e poi viene cancellato: per dati veri passa a un
  piano a pagamento (per esempio `0.1c-256mb`) prima della scadenza.
- Il disco del container non è persistente: logo, favicon e copertine caricati
  (`ORBITA_MEDIA_DIR=/data/media`) si perdono a ogni deploy o riavvio. Con un piano a pagamento si
  aggiunge un disco persistente al servizio, montato su `/data/media`:

  ```yaml
      disk:
        name: media
        mountPath: /data/media
        sizeGB: 1
  ```

  In alternativa, più avanti, uno storage a oggetti dietro `MediaStorage` (vedi README).

## Provare l'immagine in locale

```powershell
docker compose --profile app up --build
```

Avvia PostgreSQL e l'app completa con il profilo `demo` su http://localhost:8080 (account demo nel
README). `docker compose up -d` senza profilo continua ad avviare solo il database, come prima.
