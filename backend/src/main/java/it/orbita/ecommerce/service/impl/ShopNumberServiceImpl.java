package it.orbita.ecommerce.service.impl;

import java.util.UUID;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.ShopSettingsRepository;
import it.orbita.ecommerce.entity.ShopSettings;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.tenancy.TenantTransactions;

/** Numeri progressivi di ordini, resi e preventivi: chi arriva insieme aspetta il suo turno. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class ShopNumberServiceImpl {

    private final ShopSettingsRepository settings;
    private final TenantTransactions transactions;

    ShopNumberServiceImpl(ShopSettingsRepository settings, TenantTransactions transactions) {
        this.settings = settings;
        this.transactions = transactions;
    }

    String nextOrder() {
        return next("W-%05d", settings::raiseOrderCounter, settings::orderCounter);
    }

    String nextReturn() {
        return next("R-%05d", settings::raiseReturnCounter, settings::returnCounter);
    }

    String nextQuote() {
        return next("P-%05d", settings::raiseQuoteCounter, settings::quoteCounter);
    }

    private String next(String format, ToIntFunction<UUID> raise, ToLongFunction<UUID> read) {
        UUID tenantId = TenantContext.require();
        if (raise.applyAsInt(tenantId) == 0) {
            createSettings(tenantId);
            raise.applyAsInt(tenantId);
        }
        return format.formatted(read.applyAsLong(tenantId));
    }

    /** Il primo numero dell'azienda: la riga nasce in una transazione sua, cosi' la vede anche chi arriva insieme. */
    private void createSettings(UUID tenantId) {
        try {
            transactions.inTenant(tenantId, () -> settings.saveAndFlush(new ShopSettings()));
        } catch (DataIntegrityViolationException alreadyCreated) {
            // L'ha appena creata un'altra richiesta: va bene quella.
        }
    }
}
