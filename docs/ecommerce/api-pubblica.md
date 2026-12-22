# API pubblica e webhook

Servono a collegare un altro programma (gestionale, contabilità, magazzino esterno) a un'azienda su Orbita.
Sono spenti finché l'azienda non li accende da **E-commerce, Integrazioni** (`/ecommerce/integrazioni`),
con il permesso `INTEGRATIONS_MANAGE`. Spegnerli blocca subito chiavi e invii, senza cancellare nulla.

## Chiavi

Una chiave si crea dalla scheda API, con un nome, i permessi e, volendo, una scadenza. Il segreto
(`orb_...`) si vede una volta sola: nel database resta solo l'hash. Ogni chiave vale per una sola azienda.

```
curl https://<dominio>/api/public/v1/products -H "Authorization: Bearer orb_..."
```

In alternativa si usa l'header `X-Api-Key`.

| Permesso | Cosa permette |
| --- | --- |
| `PRODUCTS_READ` | leggere prodotti e varianti |
| `PRODUCTS_WRITE` | cambiare prezzo, codice a barre e vendita di una variante |
| `STOCK_READ` | leggere magazzini e giacenze |
| `STOCK_WRITE` | scrivere le giacenze contate |
| `ORDERS_READ` | leggere gli ordini, con i dati dei clienti |
| `ORDERS_WRITE` | registrare le spedizioni |

## Chiamate

Tutte sotto `/api/public/v1`, in JSON. Gli elenchi accettano `page` (da 0) e `size`, e rispondono con
`items`, `total`, `page` e `size`.

| Metodo | Percorso | Note |
| --- | --- | --- |
| GET | `/products` | filtri `q` e `status` |
| GET | `/products/{id}` | testi e varianti |
| PATCH | `/variants/{id}` | `price` (euro, IVA inclusa), `active`, `barcode`: cambia solo i campi presenti |
| GET | `/warehouses` | |
| GET | `/stock` | filtro `q` |
| GET | `/stock/{variantId}` | |
| PUT | `/stock/{variantId}` | `warehouseId`, `onHand` (pezzi contati), `note`: registra una rettifica |
| GET | `/orders` | filtri `status` e `q`, dal più recente |
| GET | `/orders/{id}` | `marketplace` (`code`, `name`, `orderId`) c'è solo per le vendite fatte su un marketplace, dove nome ed email possono mancare |
| POST | `/orders/{id}/shipments` | `carrier`, `trackingNumber`, `trackingUrl`: il cliente riceve l'avviso |

Gli errori seguono RFC 9457, con un campo `code`:

- `401`: chiave mancante, sbagliata, scaduta o revocata;
- `403`: API spenta (`INTEGRATION_API_DISABLED`) oppure chiave senza il permesso;
- `429`: troppe chiamate (`INTEGRATION_TOO_MANY_REQUESTS`). L'header `Retry-After` dice quanti secondi
  aspettare. Il limite è di 120 al minuto per chiave (`orbita.public-api.requests-per-minute`).

## Webhook

Orbita manda un `POST` agli indirizzi configurati quando succede uno degli eventi scelti: `order.placed`,
`order.paid`, `order.shipped`, `order.cancelled`, `order.refunded`, `product.changed`, `stock.changed`.
"Manda una prova" invia un `ping`.

```json
{ "id": "6fc3709d-...", "type": "stock.changed", "createdAt": "2026-12-22T12:15:26Z", "data": { } }
```

`data` è l'ordine, il prodotto o la giacenza com'è al momento dell'evento, nello stesso formato dell'API.
`id` resta uguale nei nuovi tentativi: chi riceve lo usa per scartare i doppioni. L'ordine di arrivo non è garantito.

Si risponde con un codice `2xx`. Altrimenti si riprova dopo 1 minuto, 5 minuti, 30 minuti, 2, 8 e 24 ore;
poi la consegna risulta fallita e si può rimandare a mano. Le consegne si vedono per 30 giorni.

L'indirizzo deve essere `https` e pubblico: le reti private sono rifiutate e i reindirizzamenti non si seguono.

### Verificare la firma

L'header `X-Orbita-Signature` contiene `t=<secondi>,v1=<firma>`. La firma è l'HMAC-SHA256, in esadecimale,
di `<t>.<corpo ricevuto>` con il segreto del webhook. Va calcolata sul corpo grezzo, prima di leggere il JSON.

```js
const { createHmac, timingSafeEqual } = require('node:crypto');

function isFromOrbita(header, rawBody, secret) {
  const { t, v1 } = Object.fromEntries(header.split(',').map((part) => part.split('=')));
  const expected = createHmac('sha256', secret).update(`${t}.${rawBody}`).digest();
  const received = Buffer.from(v1, 'hex');
  const recent = Math.abs(Date.now() / 1000 - Number(t)) < 300;
  return recent && received.length === expected.length && timingSafeEqual(received, expected);
}
```

## Limiti noti

- Il conteggio delle chiamate sta in memoria: con più istanze del server il limite vale per ognuna.
- L'indirizzo di un webhook si controlla a ogni invio, ma un dominio che cambia IP tra il controllo e la
  connessione potrebbe aggirarlo: in produzione conviene bloccare anche in rete l'uscita verso gli indirizzi interni.
- `stock.changed` non parte quando scade da sola la prenotazione di un carrello.
