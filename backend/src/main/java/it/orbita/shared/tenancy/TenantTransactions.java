package it.orbita.shared.tenancy;

import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Esegue codice in una transazione aperta per un tenant preciso. Hibernate fissa il tenant quando
 * apre la sessione: per leggere le appartenenze di un utente in tutti i saloni, o per scrivere in
 * un salone diverso da quello della richiesta, la transazione va aperta dopo aver cambiato tenant.
 */
@Component
public class TenantTransactions {

    private final TransactionTemplate transactions;

    public TenantTransactions(PlatformTransactionManager transactionManager) {
        this.transactions = new TransactionTemplate(transactionManager);
        // Una transazione gia' aperta ha la sessione legata al tenant di partenza: unirsi a quella
        // ignorerebbe il cambio di tenant, quindi se ne apre sempre una nuova.
        this.transactions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** Senza filtro sul tenant: vede i dati di tutti i saloni. */
    public <T> T acrossTenants(Supplier<T> action) {
        return inTenant(TenantIdentifierResolver.ROOT, action);
    }

    public <T> T inTenant(UUID tenantId, Supplier<T> action) {
        return TenantContext.callAs(tenantId, () -> transactions.execute(status -> action.get()));
    }
}
