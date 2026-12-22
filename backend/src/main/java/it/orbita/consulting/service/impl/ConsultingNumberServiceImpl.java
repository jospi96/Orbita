package it.orbita.consulting.service.impl;

import java.util.UUID;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.consulting.dao.ConsultingSettingsRepository;
import it.orbita.consulting.entity.ConsultingSettings;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.tenancy.TenantTransactions;

/** Numeri progressivi di offerte e commesse: chi arriva insieme aspetta il suo turno. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
class ConsultingNumberServiceImpl {

    private final ConsultingSettingsRepository settings;
    private final TenantTransactions transactions;

    ConsultingNumberServiceImpl(ConsultingSettingsRepository settings, TenantTransactions transactions) {
        this.settings = settings;
        this.transactions = transactions;
    }

    String nextOffer() {
        return next("O-%05d", settings::raiseOfferCounter, settings::offerCounter);
    }

    String nextProject() {
        return next("C-%05d", settings::raiseProjectCounter, settings::projectCounter);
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
            transactions.inTenant(tenantId, () -> settings.saveAndFlush(new ConsultingSettings()));
        } catch (DataIntegrityViolationException alreadyCreated) {
            // L'ha appena creata un'altra richiesta: va bene quella.
        }
    }
}
