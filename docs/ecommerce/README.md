# Modulo e-commerce: decisioni funzionali

Scaletta completa e approvata: [Orbita – Scaletta modulo e-commerce](https://claude.ai/artifact/F39s4HZ7K5fmKjpTHzGucj).
Qui sotto il riassunto delle decisioni che guidano il codice. Ogni fase ha la sua milestone su GitHub
(da "E-commerce E0 - Fondamenta" a "E-commerce E11 - Integrazioni").

## Principi

- **Aziende, non saloni.** L'e-commerce è per aziende generiche (settore `RETAIL`, modulo `ECOMMERCE`).
  Il salone resta separato.
- **Tutto configurabile o estendibile.** Come in WordPress: ciò che varia da un'azienda all'altra è
  una impostazione o un'estensione (pagamenti, spedizioni, consegna dei prodotti virtuali,
  fatturazione elettronica, marketplace).
- **Multi-tenant sempre.** Il codice resta multi-tenant: si può installare per una sola azienda o
  ospitarne molte.
- **Moduli di Orbita.** Magazzino e fatturazione sono moduli di Orbita, non sistemi esterni.

## Catalogo (E1)

- Prodotti fisici e virtuali. I virtuali usano un'estensione di consegna e possono avere giacenza limitata.
- Varianti create da attributi personalizzati (taglia, colore...): ogni variante ha codice, prezzo e,
  con il magazzino, giacenza propria.
- Chiave tecnica UUID; il codice variante è univoco per marchio del produttore (anagrafica marchi).
- Un catalogo per azienda, con categorie e sottocategorie configurabili.
- Titoli e descrizioni per ogni lingua attiva nel negozio.
- Import da CSV con anteprima obbligatoria: crea marchi, valori di attributo e categorie mancanti.

## Fasi successive

| Fase | Contenuto |
| --- | --- |
| E2 | Magazzino: più magazzini con "vendita online" e priorità, movimenti, prenotazioni a tempo, vendita sotto zero, soglie di riordino |
| E3 | Fornitori e riordino: report dalle uscite con giorni di copertura, un CSV per fornitore, ordini fornitore con carico, lotti, seriali e scadenze |
| E4 | Vetrina `/shop` (percorso configurabile) e carrello: tema esistente, menu configurabili, lingue e valute, acquisto come ospite |
| E5 | Checkout e pagamenti come estensioni (Stripe, PayPal, bonifico, contrassegno), spedizioni, ritiro, sconti |
| E6 | Ordini e back office: stati base più stati personalizzati, resi approvati dall'azienda (14 giorni, configurabile) |
| E7 | Fatturazione: fattura su richiesta e sempre con partita IVA, corrispettivi, SDI come estensione |
| E8 | Preventivi con link d'acquisto, scadenza con richiesta di proroga, righe libere |
| E9 | Report e statistiche |
| E10 | Marketing interno: newsletter e carrelli abbandonati |
| E11 | Integrazioni: API pubblica e webhook (disattivabili), marketplace |

Sconti, codici promozionali, paesi e regole IVA sono configurabili da admin o manager.
Le regole fiscali (corrispettivi, numerazioni) vanno confermate con un commercialista.

## Magazzino (E2)

- Solo i magazzini attivi con "vendita online" contano per il negozio. Si preleva in ordine di
  priorità; se un magazzino non basta l'ordine si divide (spedizioni divise). L'azienda sceglie se
  addebitare le spedizioni in più: il cliente lo vede prima di pagare.
- Movimenti: carico (con costo, aggiorna il costo medio ponderato), vendita, reso, rettifica
  inventariale (giacenza contata), trasferimento tra magazzini.
- Prenotazione al checkout: 15 minuti di base, modificabili. Scaduta, la merce torna disponibile.
- Per prodotto: giacenza seguita o illimitata (default: fisici seguiti, virtuali illimitati) e
  vendita sotto zero.
- Soglia di riordino per variante: quando la disponibilità online la raggiunge parte l'evento `StockLow`.

## Fornitori e riordino (E3)

- Anagrafica fornitori; per ogni variante uno o più fornitori con codice, prezzo d'acquisto e
  giorni di consegna. Uno è il fornitore abituale.
- Report di riordino: media delle vendite nel periodo impostato (30 giorni di base), giorni di
  copertura della giacenza libera, quantità suggerita = vendite attese nei giorni di consegna più
  la scorta di sicurezza (7 giorni di base, e almeno la soglia di riordino + 1), meno giacenza
  libera e merce già ordinata. Un CSV per ogni fornitore.
- Ordini ai fornitori (numerati OF-00001...): bozza, anche dal riordino, invio, carico della merce
  arrivata anche parziale. Il carico registra il costo e aggiorna il costo medio ponderato.
- Nuovo ordine fornitore: ricerca per codice articolo, codice del fornitore o nome; articoli fuori
  listino con codice e prezzo che si salvano nel listino; prodotto nuovo creato in bozza dal
  modulo. Le bozze si modificano finché non sono inviate.
- Formato ordine per fornitore: campi da esportare, ordine e nome delle colonne, separatore,
  virgola decimale e intestazione. Ogni ordine si scarica in CSV in quel formato. È il punto dove si
  aggiungerà l'invio tramite le API del fornitore.
- Lotti, scadenze e numeri di serie attivabili per prodotto. Le vendite prelevano dal lotto che
  scade prima; i numeri di serie si registrano al carico e la vendita scarica il pezzo entrato per
  primo (chi prepara l'ordine può cambiarlo prima di spedire).

## Vetrina e carrello (E4)

- La vetrina pubblica vive sotto `/shop` (API `/api/v1/shop`, senza login). Il negozio si riconosce dal dominio (header `X-Shop-Domain` o Host): ogni azienda può avere più insegne (`Storefront`), ciascuna con uno o più domini. Se il dominio è sconosciuto e l'installazione ha una sola insegna attiva, si usa quella.
- Stato prodotto: bozza, "in vendita localmente" (`LOCAL`), "pubblicato online" (`PUBLISHED`). Solo i pubblicati compaiono in vetrina.
- Menu configurabile (max 3 livelli) con etichette per lingua; nomi delle categorie traducibili; sezione "Dicono di noi"; footer con i dati aziendali.
- Più lingue e valute per insegna. Cambi BCE aggiornati ogni giorno; il cliente sceglie la valuta, gli importi convertiti sono arrotondati al centesimo; si possono fissare prezzi per valuta sulla variante.
- Foto prodotto (collegabili alle varianti); senza foto la vetrina mostra un segnaposto.
- Carrello anonimo salvato sul server per 60 giorni (pulizia notturna). Entrando con l'account si unisce a quello salvato.
- Permesso `STOREFRONT_MANAGE` per il back office "Negozio online".

Limiti noti (E4): il percorso `/shop` è fisso; le insegne condividono tema, catalogo e prodotti pubblicati; filtri e paginazione sono in memoria; checkout e pagamento non ci sono ancora; niente rendering lato server/SEO; i cambi BCE richiedono accesso alla rete in produzione.

## Checkout e pagamenti (E5, prima parte)

- Il checkout si apre dal carrello (`/shop/checkout`): la merce si prenota per i minuti impostati nel magazzino (15 di base) e il cliente vede il timer. Se cambia il carrello la prenotazione si libera; scaduto il tempo si riapre il checkout e il timer riparte.
- Acquisto da ospite: email, nome, cognome, telefono facoltativo. L'ordine si segue con un link segreto (`/shop/order/{token}`). Chi vuole può creare un account (E6).
- Consegna: spedizione all'indirizzo, ritiro in sede, oppure nessuna se l'ordine ha solo prodotti virtuali.
- Spedizioni a zone (gruppi di paesi, più una zona facoltativa "tutti gli altri paesi"). Ogni zona ha tariffe a prezzo fisso, per peso (grammi, nuovo campo della variante) o per importo, con soglia di gratuità. Importi in euro IVA inclusa, convertiti nella valuta del carrello.
- Ordini divisi tra magazzini: se l'azienda addebita le spedizioni in più, ogni pacco costa la tariffa scelta e il cliente lo vede prima di confermare.
- Punti di ritiro: un magazzino con indirizzo, orari e costo (anche zero). Scelto il ritiro, la merce si preleva prima da quel magazzino.
- Pagamenti come estensioni (`PaymentMethod`): bonifico (IBAN e causale nell'ordine, merce prenotata finché arriva il pagamento, annullo automatico dopo 7 giorni configurabili) e pagamento alla consegna o al ritiro (ordine subito in preparazione, merce scaricata, supplemento facoltativo).
- Fattura su richiesta: codice fiscale o partita IVA, codice SDI o PEC, indirizzo (quello di spedizione se manca). I dati restano sull'ordine; la fattura la emette il modulo fatturazione (E7).
- IVA: aliquota per prodotto, salvata su ogni riga; spedizione e supplementi prendono l'aliquota più alta dell'ordine (da confermare con il commercialista).
- Ordini numerati `W-00001...`; eventi `OrderPlaced`, `OrderPaid`, `OrderCancelled` per magazzino e fatturazione.
- Back office "Negozio online": schede Ordini (elenco, dettaglio, "pagamento ricevuto", annullo), Spedizioni e Ritiro in sede.

## Pagamenti online e sconti (E5, seconda parte)

- Stripe (estensione `PAYMENT_STRIPE`): chiave pubblicabile, chiave segreta e, facoltativo, il segreto del webhook. Alla conferma si crea un PaymentIntent e il cliente paga sulla pagina dell'ordine con il Payment Element di Stripe (carte, Apple Pay, Google Pay e gli altri metodi attivi sul conto). Webhook da configurare su Stripe: `https://<dominio del negozio>/api/v1/shop/payments/PAYMENT_STRIPE/webhook`, evento `payment_intent.succeeded`; la firma si verifica con il segreto.
- PayPal (estensione `PAYMENT_PAYPAL`): Client ID, Secret e ambiente (`live`, altrimenti sandbox). Il cliente approva sul sito di PayPal e torna sulla pagina dell'ordine, dove l'importo si incassa (cattura).
- Al ritorno sulla pagina dell'ordine si chiede sempre l'esito al provider; ritorno e webhook segnano pagato l'ordine una volta sola. La merce resta prenotata 30 minuti mentre il cliente paga, poi l'ordine si annulla da solo. Un pagamento che arriva su un ordine già annullato finisce nel log: va rimborsato dal sito del provider.
- L'indirizzo di ritorno del pagamento deve stare sul dominio del negozio (o su localhost in sviluppo).
- Regole automatiche (scheda Sconti): "sopra X euro" con sconto in percentuale, importo fisso o spedizione gratuita, e "compri N paghi M" (gratis i pezzi meno cari di ogni gruppo). Valgono su tutto il catalogo o su prodotti e categorie scelti, con date facoltative, e si sommano tra loro.
- Codici sconto: percentuale, importo fisso o spedizione gratuita, con date, spesa minima, utilizzi totali e per cliente (per email). Un codice per ordine, applicato dopo le regole; un ordine annullato restituisce l'utilizzo. Soglie e importi sono in euro IVA inclusa; lo sconto non supera il totale dei prodotti.
- Spedizione: soglie di gratuità e tariffe a importo guardano il totale già scontato. L'IVA dello sconto si ripartisce sulle righe in proporzione.
- Sull'ordine restano codice usato e totale degli sconti.

Da provare con le chiavi di test sul proprio PC: Stripe e PayPal non sono raggiungibili dall'ambiente di sviluppo remoto, quindi i test automatici usano un finto Stripe e risposte simulate di PayPal.

## Ritocchi alla vetrina e al back office (E5.1)

- "Dicono di noi" è uno slider: quattro opinioni alla volta (due su tablet, una su telefono), frecce e scorrimento col dito, passaggio automatico ogni 6 secondi che si ferma col mouse o la tastiera.
- Immagine della home: ogni insegna può avere un'immagine (scheda "Insegne e footer") che nella home sostituisce il nome del negozio. Senza immagine si vede il nome. Usa il tipo di immagine `COVER` e il campo `hero_media_id`.
- Testata del negozio: selettori di lingua e valuta più piccoli, carrello con icona più grande e contatore sull'angolo.
- Magazzino: nella scheda Giacenze una spunta "Pubblica" porta il prodotto in vendita online (`PUBLISHED`); toglierla lo lascia in vendita in sede (`LOCAL`). La spunta c'è solo se l'azienda ha l'e-commerce e l'utente gestisce i prodotti. Vale per tutto il prodotto, non per la singola variante.
- Menu: "Catalogo" e "Negozio online" stanno sotto un'unica voce **E-commerce** (`/ecommerce/negozio`, `/ecommerce/catalogo`); i vecchi indirizzi `/catalogo` e `/negozio` rimandano alle nuove pagine.

## Ordini, resi e account (E6)

- Stati base: in attesa di pagamento, pagato, in preparazione, spedito, pronto per il ritiro, consegnato, annullato, rimborsato. L'azienda aggiunge i suoi (scheda "Stati, resi e avvisi"): ognuno sta dentro uno stato base, che continua a decidere cosa si può fare con l'ordine. Quando lo stato base cambia, quello dell'azienda si toglie. Uno stato può restare interno.
- Preparazione: lista di prelievo per magazzino, stampabile, con i numeri di serie. Il pezzo assegnato in automatico si cambia con un altro dello stesso magazzino finché l'ordine non parte.
- Spedizione: uno o più colli con corriere, numero e link. Il cliente li vede sulla pagina dell'ordine. Ritiro in sede: "pronto al ritiro", poi "ritirato". Con il pagamento alla consegna l'incasso si segna insieme alla consegna.
- Annullo: si può fare finché l'ordine non è spedito. La merce torna nei magazzini da cui era uscita e l'incassato si rimborsa.
- Resi: il cliente li chiede dalla pagina dell'ordine, anche per una parte dei pezzi, quando l'ordine è spedito o entro i giorni impostati dalla consegna (14 di base). L'azienda approva o rifiuta, registra il rientro (quanti pezzi tornano vendibili e in quale magazzino) e rimborsa. L'importo proposto è il prezzo pagato al netto degli sconti, più la spedizione se torna tutto l'ordine (regola modificabile).
- Annullo del cliente: dalla pagina dell'ordine entro i minuti impostati (60 di base, 0 per non permetterlo), se non è ancora spedito. La merce torna disponibile e l'importo pagato segue le regole dei rimborsi. Non vale per gli ordini dei marketplace.
- Assistenza: dal suo account il cliente apre una richiesta, anche su un suo ordine. Lo staff con `SUPPORT_MANAGE` risponde dalla pagina Assistenza e il cliente riceve anche un'email. Chi non ha un account usa la chat Domande, dall'icona in basso a destra, con nome ed email; alle domande standard può rispondere un assistente automatico. I messaggi dei clienti arrivano per email agli amministratori o all'indirizzo scelto nella pagina Assistenza.
- Rimborsi: totali o parziali, anche senza reso. Con Stripe e PayPal i soldi tornano da soli (con una chiave di idempotenza, quindi un nuovo tentativo non paga due volte); con bonifico e contrassegno si registra il rimborso e il versamento lo fa l'azienda.
- Account cliente, separato dallo staff: registrazione, accesso con password o con Google, dati personali, ordini. Si crea anche dal checkout con una spunta. Gli ordini fatti da ospite con la stessa email compaiono solo dopo aver confermato l'email. La sessione dura 30 giorni e sta nell'header `X-Shop-Account`; nel database c'è solo l'hash del segreto. Accessi, registrazioni e richieste di nuova password hanno un limite di tentativi.
- "Accedi con Google": l'azienda crea un client ID su Google Cloud (applicazione web, con il dominio del negozio tra le origini autorizzate) e lo scrive nelle impostazioni. Il backend verifica firma, destinatario ed email.
- Avvisi al cliente, in italiano o in inglese secondo la lingua dell'ordine: ordine ricevuto, pagamento ricevuto, spedito, pronto al ritiro, annullato, rimborsato, reso richiesto, approvato o rifiutato. L'azienda sceglie i canali tra email, SMS e WhatsApp. I link portano al primo dominio dell'insegna o, se non c'è, a `ORBITA_SHOP_BASE_URL`; senza nessuno dei due la conferma dell'email e il recupero della password non partono.
- Eventi nuovi: `OrderShipped`, `OrderRefunded`, `ShopMessageRequested`.

Limiti noti (E6): le email partono solo con un server SMTP configurato (`ORBITA_SMTP_HOST`), altrimenti si scrivono nel log. SMS e WhatsApp si possono scegliere ma manca ancora il fornitore che li spedisce: le notifiche risultano non inviate. Telegram non c'è per i clienti del negozio, perché serve che il cliente apra prima una chat con un bot. L'accesso con Google va provato con un client ID vero.

## Fatturazione (E7)

La pagina è **E-commerce, Fatturazione** (`/ecommerce/fatturazione`). Permessi: `INVOICES_READ` per consultare e scaricare, `INVOICES_MANAGE` per emettere e configurare.

- Si attiva salvando i dati fiscali dell'azienda. Da quel momento ogni ordine incassato ha una fattura, se il cliente l'ha chiesta o ha lasciato la partita IVA, oppure entra nel registro dei corrispettivi (regola modificabile). Gli ordini incassati prima si fatturano a mano, scrivendo il numero dell'ordine.
- Se mancano dati (per esempio il codice fiscale), la vendita finisce nell'elenco "Da sistemare" e si può riprovare o correggere.
- Chi chiede la fattura dopo l'acquisto: si emette dal numero d'ordine e il corrispettivo si storna da solo.
- Rimborsi: nota di credito se l'ordine ha una fattura, altrimenti una riga negativa nei corrispettivi.
- Sezionali: numerazione per tipo di documento e, volendo, per insegna, con formato libero (`{n}`, `{yyyy}`) e ripartenza annuale.
- Invio allo SDI tramite estensione (`EInvoiceProvider`). La prima è Aruba (`EINVOICE_ARUBA`): utente, password e ambiente (`live`, altrimenti demo). Un lavoro ogni due minuti invia i documenti pronti e legge gli esiti (`orbita.billing.sdi.cron`). Senza estensione si scarica il file XML, si carica sul portale e si scrive l'esito a mano.
- Un documento scartato si corregge e si rimanda con lo stesso numero e la stessa data.
- Il cliente scarica la copia di cortesia in PDF dalla pagina dell'ordine e riceve un avviso quando il documento è pronto.
- Per il commercialista: CSV delle fatture, CSV dei corrispettivi e zip dei file XML, per periodo.
- Eventi: `InvoiceIssued`, `InvoiceRejected`.

IVA per paese (permesso `STOREFRONT_MANAGE`): per ogni paese di destinazione si sceglie se ai privati si applica l'IVA italiana, quella del paese (OSS) o nessuna, e se le aziende di quel paese comprano senza IVA. Una regola vale per "tutti gli altri paesi". Il ritiro in sede ha sempre l'IVA italiana; i prodotti virtuali seguono il paese di fatturazione. Il prezzo per il cliente non cambia: cambia la parte di IVA. Un pulsante precompila i paesi UE con le aliquote ordinarie pubblicate su [europa.eu](https://europa.eu/youreurope/business/taxation/vat/vat-rules-rates).

Limiti noti (E7): i file XML non sono stati validati con lo schema ufficiale dell'Agenzia delle Entrate e Aruba non è stata provata con un account vero (le API richiedono un account Premium). Le partite IVA estere si riconoscono dal prefisso, senza controllo su VIES. Il registro dei corrispettivi è interno: non li trasmette all'Agenzia. Regole OSS, codici natura e corrispettivi vanno confermati con il commercialista.

## Preventivi (E8)

Scheda **Preventivi** del negozio online (`/ecommerce/negozio`), permesso `STOREFRONT_MANAGE`. Il cliente apre `/shop/quote/<token>`.

- L'operatore scrive cliente, righe, scadenza e messaggio, e manda il link via email (o lo copia). Un preventivo inviato si può modificare e rimandare: se il cliente ha aperto la versione vecchia, al pagamento gli si chiede di rileggerlo.
- Ogni riga ha prezzo, sconto e spedizione suoi. Le righe del catalogo prendono codice e aliquota dal prodotto; le **righe libere** hanno descrizione, aliquota e, volendo, codice e costo.
- Pagata una riga libera, l'articolo entra tra quelli da ordinare nel report di riordino, a meno di togliere la spunta. In fattura va con la sua descrizione e la sua aliquota.
- Pagamento subito dal link, oppure accettazione e pagamento in seguito: si sceglie per ogni preventivo, con un valore proposto nelle impostazioni. Un preventivo accettato non scade.
- Il cliente può chiedere una proroga, anche a preventivo scaduto; l'operatore cambia la data e rimanda.
- L'ordine nato da un preventivo ha canale "Preventivi" e segue pagamenti, resi e fatturazione degli altri. Se si annulla prima del pagamento il preventivo torna disponibile.

Limiti noti (E8): i codici sconto e le regole automatiche non valgono sui preventivi. La merce si prenota quando il cliente ordina, non quando riceve il preventivo.

## Report e statistiche (E9)

Pagina **E-commerce, Report** (`/ecommerce/report`), permesso `REPORTS_VIEW` (amministratore e manager). Il modulo `report` non copia dati: legge ordini, catalogo e magazzino a ogni richiesta e salva solo gli invii programmati.

- Statistiche: vendite, ordini, valore medio e margine confrontati con il periodo di pari durata subito prima, andamento, classifiche per prodotto, categoria, marchio, canale e paese, situazione del magazzino. Ogni grafico apre la sua tabella.
- Tabelle: vendite per periodo, prodotto, categoria, marchio, canale e paese; margini per prodotto e per ordine; valore del magazzino, prodotti fermi, sotto scorta, lotti in scadenza. Tutte si esportano in Excel e CSV.
- Le vendite sono gli ordini pagati, nel giorno del pagamento e in euro, con lo sconto diviso in proporzione sulle righe. I rimborsi si tolgono dall'ordine a cui si riferiscono, anche se fatti in un altro periodo: un reso pesa sugli articoli resi, un rimborso libero su tutto l'ordine. Gli ordini annullati non contano.
- Il margine è il ricavo senza IVA meno il costo medio ponderato del giorno della vendita, che dal rilascio di E9 si salva sul movimento di scarico; per le vendite di prima vale il costo medio attuale. Le righe libere usano il costo scritto sul preventivo. I pezzi resi ma non rimessi in magazzino restano un costo. Spedizione e supplementi sono fuori dal margine, e le righe senza un costo noto si contano a parte.
- Invii via email: report, formato, frequenza (ogni giorno, lunedì, primo del mese) e fino a dieci destinatari. Partono dopo le 7 con l'ultimo periodo completo (`orbita.reports.cron`); se un invio fallisce si riprova ogni ora. "Invia ora" lo manda subito.
- Registro attività: le operazioni del back office (ordini, resi, rimborsi, preventivi, prodotti, magazzino, fornitori, sconti, spedizioni, fatture, impostazioni) finiscono nel registro della piattaforma. Chi gestisce gli utenti dell'azienda (`USERS_MANAGE`) vede quelle della sua azienda nella scheda "Registro attività".

Limiti noti (E9): le email partono solo con un server SMTP configurato (`ORBITA_SMTP_HOST`), altrimenti si scrivono nel log. Un periodo può durare al massimo tre anni. Un prodotto in più categorie conta in ognuna. Il registro mostra le ultime 500 voci.

## Marketing e recensioni (E10)

Pagina **E-commerce, Marketing** (`/ecommerce/marketing`), permesso `MARKETING_MANAGE` legato al modulo `MARKETING`. Le recensioni stanno nella scheda **Recensioni** del negozio online, permesso `STOREFRONT_MANAGE`.

- Recensioni: può scrivere solo chi ha comprato il prodotto, dalla pagina del suo ordine, una volta spedito. Voto da 1 a 5, titolo e testo facoltativi. Di base si pubblicano dopo l'approvazione (regola modificabile). L'azienda risponde, le toglie dal negozio o le mostra nella home. Volendo, il cliente riceve un invito a recensire dopo un numero di giorni dalla consegna (`orbita.shop.review-request-cron`).
- Newsletter: ci si iscrive dal fondo pagina del negozio o al checkout, e l'iscrizione vale solo dopo la conferma via email. Ogni messaggio ha il link per disiscriversi. L'azienda scrive il testo, sceglie i prodotti, vede l'anteprima, manda una prova e invia subito o a un orario scelto. Gli iscritti si esportano in CSV.
- Carrelli abbandonati: uno o due promemoria dopo le ore scelte, con un codice sconto facoltativo. Vanno a chi ha un account verificato o ha spuntato la casella al checkout. Il link riapre il carrello su qualsiasi dispositivo. La pagina mostra ordini e valore recuperati.
- Gli invii passano dal modulo `notification`, a blocchi (`orbita.marketing.batch-size`, `orbita.marketing.campaign-delay`, `orbita.marketing.cart-delay`).

Limiti noti (E10): le email partono solo con un server SMTP configurato (`ORBITA_SMTP_HOST`), altrimenti si scrivono nel log e risultano comunque inviate; aperture e clic non si misurano. Gli iscritti non si importano da un file. Il testo dei consensi e l'informativa privacy vanno controllati da un consulente prima di attivare newsletter e promemoria.

## Integrazioni (E11)

Pagina **E-commerce, Integrazioni** (`/ecommerce/integrazioni`), permesso `INTEGRATIONS_MANAGE`. È tutto spento finché l'azienda non lo attiva.

- API pubblica e webhook per prodotti, giacenze e ordini: guida in [api-pubblica.md](api-pubblica.md).
- Google Shopping (`MARKETPLACE_GOOGLE`) e Facebook e Instagram (`MARKETPLACE_META`): Orbita prepara un catalogo a un indirizzo segreto, da incollare in Merchant Center o in Commerce Manager, che lo leggono da soli. L'indirizzo si può cambiare. Usa il dominio dell'insegna, che quindi deve essere configurato.
- eBay (`MARKETPLACE_EBAY`): pubblica i prodotti come inserzioni. Servono un account sviluppatore, il refresh token del venditore, la sede di spedizione, le regole di vendita e una categoria.
- Amazon (`MARKETPLACE_AMAZON`): aggiunge un'offerta ai prodotti che Amazon conosce già, trovati dal codice a barre. Non crea schede nuove. Servono un'app SP-API e il refresh token del venditore.
- Per ogni canale si scelgono insegna, prodotti, categorie e pezzi da tenere da parte per non vendere due volte lo stesso articolo.
- Con eBay e Amazon prezzi e giacenze si allineano ogni cinque minuti, o subito con "Allinea adesso". Gli articoli rifiutati mostrano il motivo e si riprovano dopo sei ore o appena cambiano.
- Le vendite fatte su eBay e Amazon diventano ordini di tipo `MARKETPLACE`, divisi per marketplace, in **Negozio online, Ordini**: si filtrano per origine e per "Da completare".
  - Con partita IVA valida e indirizzo completo l'ordine genera la fattura, altrimenti va nei corrispettivi del giorno in cui il cliente ha pagato. La fattura si può emettere anche dopo, dall'ordine: il corrispettivo viene stornato.
  - Cliente, indirizzo, prezzi, aliquota e prodotto che il canale non comunica li scrive l'operatore dall'ordine. Senza prezzi, aliquota o prodotto l'ordine non va in fattura né nei corrispettivi. Quello che scrive l'operatore non viene sovrascritto dal canale.
  - Le giacenze scendono subito. Se la merce non basta l'ordine arriva lo stesso e lo segnala. Gli ordini spediti dal magazzino di Amazon non toccano le giacenze.
  - Spedizioni e annullamenti fatti sul canale arrivano da soli; i rimborsi solo da eBay. Al cliente scrive il marketplace, non Orbita.
- Un canale nuovo è un bean che implementa `CatalogFeed` o `ListingChannel`.
- Eventi nuovi: `ProductChanged`, `StockChanged`.

Limiti noti (E11): Google, Meta, eBay e Amazon non sono stati provati con account veri; i test usano risposte simulate. Spedizioni e rimborsi registrati in Orbita non vengono comunicati al marketplace, e i rimborsi fatti su Amazon vanno registrati a mano nell'ordine. Non sono gestite l'IVA versata dal marketplace per vendite fuori dall'UE e le vendite da magazzini Amazon esteri. Non c'è collegamento a un registratore di cassa. Spegnere un canale non chiude le inserzioni: prima vanno tolti i prodotti. La scadenza di una prenotazione e il cambio di una foto arrivano al canale al primo allineamento, non subito. Gestionali e contabilità esterni si collegano tramite API e webhook, senza connettori pronti.
