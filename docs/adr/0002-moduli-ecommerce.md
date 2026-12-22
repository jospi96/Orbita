# ADR 0002 - Moduli dell'e-commerce

- **Stato:** accettata
- **Data:** 20 dicembre 2026
- **Decisa da:** Josuè

## Contesto

Orbita deve vendere online per aziende di qualsiasi tipo, integrandosi con magazzino e fatturazione.
Le aziende hanno esigenze molto diverse (pagamenti, corrieri, prodotti virtuali, fatturazione
elettronica), quindi il sistema deve essere configurabile ed estendibile come WordPress.

## Decisione

L'e-commerce è diviso in moduli Spring Modulith indipendenti, con le regole dell'[ADR 0001](0001-monolite-modulare.md):

| Modulo | Responsabilità | Fase |
| --- | --- | --- |
| `extension` | registro delle estensioni (SPI `ExtensionProvider`) e loro configurazione per azienda | E0 |
| `product` | catalogo: marchi, attributi, categorie, prodotti, varianti, traduzioni, import CSV | E1 |
| `inventory` | magazzini, giacenze, movimenti, prenotazioni, lotti e seriali, fornitori e riordino | E2, E3 |
| `ecommerce` | vetrina, carrello, checkout, ordini, preventivi, resi, sconti, recensioni | E4–E6, E8, E10 |
| `billing` | documenti fiscali, numerazioni, corrispettivi, invio SDI tramite estensione | E7 |
| `report` | statistiche, margini, esportazioni e invii programmati; legge gli altri moduli dai loro service | E9 |
| `marketing` | iscritti, newsletter e promemoria dei carrelli; gli invii passano da `notification` | E10 |
| `integration` | API pubblica con chiavi e webhook, spenti finché l'azienda non li attiva | E11 |
| `marketplace` | cataloghi (Google, Meta) e marketplace (eBay, Amazon) come estensioni | E11 |

Il flusso tra moduli passa per eventi:

1. `ecommerce` chiede a `inventory` di prenotare la merce al checkout (15 minuti).
2. Pagato l'ordine, `ecommerce` pubblica un evento d'ordine confermato; `inventory` scarica la
   giacenza e `billing` emette fattura o corrispettivo.
3. Resi e annullamenti pubblicano eventi che ricaricano il magazzino e generano note di credito.

Le estensioni sono bean che implementano `ExtensionProvider`: dichiarano codice, tipo e
impostazioni. Ogni azienda le attiva e le configura dalla pagina Catalogo → Estensioni; i valori
segreti non tornano mai al frontend.

I permessi dell'e-commerce (`PRODUCTS_MANAGE`, `EXTENSIONS_MANAGE`, `INVOICES_MANAGE` e gli altri) sono legati al modulo
`ECOMMERCE`: un'azienda che non lo ha attivo non li riceve nel profilo.

## Conseguenze

- Un'azienda può usare solo il catalogo e il magazzino senza vetrina, o la vetrina con fatturazione esterna.
- Le integrazioni (Stripe, corrieri, SDI, marketplace) si aggiungono senza toccare il nucleo.
- Le varianti copiano il marchio del prodotto: il vincolo di unicità del codice per marchio resta
  dentro una sola tabella.
