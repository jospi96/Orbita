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
| E2 | Magazzino: più magazzini, flag "vendita online", priorità, giacenze, lotti, seriali, scadenze |
| E3 | Vetrina `/shop` (percorso configurabile), tema esistente, menu configurabili, lingue e valute |
| E4 | Carrello e checkout: anche come ospite, prenotazione della merce per 15 minuti con timer |
| E5 | Pagamenti come estensioni (Stripe, PayPal, bonifico, contrassegno), account per azienda |
| E6 | Spedizioni: tabelle tariffe, ritiro in sede, spedizioni divise con avviso al cliente |
| E7 | Ordini: stati base più stati personalizzati, resi approvati dall'azienda (14 giorni, configurabile) |
| E8 | Preventivi con link d'acquisto, scadenza con richiesta di proroga, righe libere |
| E9 | Fatturazione: fattura su richiesta e sempre con partita IVA, corrispettivi, SDI come estensione |
| E10 | Fornitori e riordino: report dalle uscite con giorni di copertura, un CSV per fornitore, carico merce |
| E11 | Report e statistiche, API pubblica e webhook (disattivabili), marketplace, marketing interno |

Sconti, codici promozionali, paesi e regole IVA sono configurabili da admin o manager.
Le regole fiscali (corrispettivi, numerazioni) vanno confermate con un commercialista.
