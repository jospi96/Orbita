package it.orbita.shared.activity;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * Operazione amministrativa da annotare nel registro attività. La pubblicano i service dei moduli;
 * il modulo Piattaforma la salva con l'utente che l'ha eseguita. Resta dentro l'applicazione: non
 * e' un evento di integrazione.
 *
 * @param action codice breve, es. {@code TENANT_SUSPENDED}
 * @param summary descrizione leggibile, es. "Salone Demo sospeso"
 * @param tenantId salone interessato, null per le impostazioni della piattaforma
 */
public record ActivityRecorded(
        String action, String summary, @Nullable UUID tenantId) {}
