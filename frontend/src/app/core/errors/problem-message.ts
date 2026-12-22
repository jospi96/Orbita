import { HttpErrorResponse } from '@angular/common/http';

/** Corpo di errore del backend (RFC 9457, Problem Details). */
export interface Problem {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  code?: string;
}

const NETWORK_ERROR = 'Server non raggiungibile: controlla la connessione e riprova.';
const UNKNOWN_ERROR = 'Qualcosa non ha funzionato: riprova tra poco.';

/** Messaggio da mostrare all'utente per un errore HTTP o di qualsiasi altro tipo. */
export function problemMessage(error: unknown): string {
  if (error instanceof HttpErrorResponse) {
    const problem = problemOf(error);
    // 0: rete assente; 502-504: il proxy non raggiunge il backend (spento o in riavvio). Con un codice
    // applicativo invece ha risposto il backend: non va un servizio esterno, e il dettaglio dice quale.
    const gateway = error.status >= 502 && error.status <= 504;
    if (error.status === 0 || (gateway && !problem?.code)) {
      return NETWORK_ERROR;
    }
    return problem?.detail ?? problem?.title ?? UNKNOWN_ERROR;
  }
  return UNKNOWN_ERROR;
}

/** Codice applicativo del backend (es. IDENTITY_INVALID_CREDENTIALS), se presente. */
export function problemCode(error: unknown): string | null {
  return error instanceof HttpErrorResponse ? (problemOf(error)?.code ?? null) : null;
}

/** Le chiamate senza risposta (per esempio le cancellazioni) ricevono il corpo dell'errore come testo. */
function problemOf(error: HttpErrorResponse): Problem | null {
  const body: unknown = error.error;
  if (typeof body !== 'string') {
    return body as Problem | null;
  }
  try {
    return JSON.parse(body) as Problem | null;
  } catch {
    return null;
  }
}
