package it.orbita.billing.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

import it.orbita.billing.dao.BillingDocumentRepository;
import it.orbita.billing.dao.BillingSettingsRepository;
import it.orbita.billing.entity.BillingDocument;
import it.orbita.billing.entity.BillingSettings;
import it.orbita.billing.event.InvoiceRejected;
import it.orbita.billing.exception.BillingErrorCode;
import it.orbita.billing.model.SdiStatus;
import it.orbita.billing.service.SdiExchangeService;
import it.orbita.billing.spi.EInvoiceException;
import it.orbita.billing.spi.EInvoiceFile;
import it.orbita.billing.spi.SdiOutcome;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.tenancy.TenantTransactions;

/** Invio e lettura degli esiti. I limiti per giro rispettano quelli degli intermediari (12 letture al minuto). */
@Service
class SdiExchangeServiceImpl implements SdiExchangeService {

    private static final Logger LOG = LoggerFactory.getLogger(SdiExchangeServiceImpl.class);
    private static final Limit BATCH = Limit.of(10);
    private static final Duration FIRST_CHECK = Duration.ofMinutes(10);
    private static final Duration MIN_WAIT = Duration.ofMinutes(15);
    private static final Duration MAX_WAIT = Duration.ofHours(12);
    /** Oltre questo tempo lo SDI ha gia' risposto: l'esito va cercato a mano. */
    private static final Duration GIVE_UP = Duration.ofDays(15);

    private final BillingDocumentRepository documents;
    private final BillingSettingsRepository settings;
    private final SdiProviderServiceImpl providers;
    private final DocumentIssuerServiceImpl issuer;
    private final TenantTransactions transactions;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    SdiExchangeServiceImpl(
            BillingDocumentRepository documents,
            BillingSettingsRepository settings,
            SdiProviderServiceImpl providers,
            DocumentIssuerServiceImpl issuer,
            TenantTransactions transactions,
            ApplicationEventPublisher events,
            Clock clock) {
        this.documents = documents;
        this.settings = settings;
        this.providers = providers;
        this.issuer = issuer;
        this.transactions = transactions;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public int sendDue() {
        return forEachDue(SdiStatus.READY, id -> transmit(id).getSdiStatus() == SdiStatus.SENT);
    }

    @Override
    public int refreshDue() {
        return forEachDue(SdiStatus.SENT, this::refresh);
    }

    /** Lavora ogni documento nella sua azienda; un errore rimanda quel documento e non ferma gli altri. */
    private int forEachDue(SdiStatus status, Predicate<UUID> action) {
        List<Object[]> due = transactions.acrossTenants(() -> documents.due(status, clock.instant(), BATCH));
        int done = 0;
        for (Object[] row : due) {
            UUID tenantId = (UUID) row[0];
            UUID id = (UUID) row[1];
            try {
                if (Boolean.TRUE.equals(transactions.inTenant(tenantId, () -> action.test(id)))) {
                    done++;
                }
            } catch (RuntimeException e) {
                LOG.warn("Documento {} non scambiato con lo SDI: {}", id, e.getMessage());
                transactions.inTenant(tenantId, () -> {
                    postpone(id, e);
                    return null;
                });
            }
        }
        return done;
    }

    private void postpone(UUID id, RuntimeException problem) {
        documents
                .lockById(id)
                .ifPresent(document -> document.exchangeFailed(
                        Objects.requireNonNullElse(problem.getMessage(), "Errore imprevisto"),
                        clock.instant().plus(wait(document))));
    }

    /**
     * Invia un documento pronto. Se l'intermediario rifiuta il file il documento diventa scartato; gli
     * altri problemi (rete, credenziali) sono eccezioni e il documento resta da inviare.
     */
    BillingDocument transmit(UUID id) {
        // Prima le impostazioni e poi il documento, come nell'emissione: evita blocchi incrociati.
        BillingSettings current = settings.lock().orElseThrow();
        BillingDocument document = lock(id);
        document.requireReady();
        SdiProviderServiceImpl.ActiveProvider active = providers
                .active()
                .orElseThrow(() -> new BusinessRuleException(
                        BillingErrorCode.PROVIDER_MISSING,
                        "Nessun intermediario attivo: attivane uno nelle estensioni o carica il file XML a mano"));
        if (!active.provider().transmitterId().equals(document.getTransmitterId())) {
            issuer.prepareFile(document, current);
        }
        Instant now = clock.instant();
        try {
            String reference = active.provider()
                    .send(new EInvoiceFile(document.getFileName(), document.getXml()), active.configuration());
            document.markSent(active.provider().displayName(), reference, now, now.plus(FIRST_CHECK));
        } catch (EInvoiceException e) {
            if (!e.isFileRefused()) {
                throw e;
            }
            document.close(SdiStatus.REJECTED, e.getMessage(), now);
            announceRejection(document);
        }
        return document;
    }

    private boolean refresh(UUID id) {
        BillingDocument document = lock(id);
        String reference = document.getSdiReference();
        Optional<SdiProviderServiceImpl.ActiveProvider> active = providers.active();
        if (reference == null || active.isEmpty() || document.getSdiStatus() != SdiStatus.SENT) {
            document.stopChecking(null);
            return false;
        }
        Instant now = clock.instant();
        Optional<SdiOutcome> outcome =
                active.get().provider().outcome(reference, active.get().configuration());
        if (outcome.isPresent()) {
            document.close(outcome.get().status(), outcome.get().message(), now);
            if (outcome.get().status() == SdiStatus.REJECTED) {
                announceRejection(document);
            }
            return true;
        }
        if (document.getSentAt() != null && document.getSentAt().plus(GIVE_UP).isBefore(now)) {
            document.stopChecking("Nessun esito dopo 15 giorni: controlla sul portale dell'intermediario");
        } else {
            document.checkAgainAt(now.plus(wait(document)));
        }
        return false;
    }

    void announceRejection(BillingDocument document) {
        events.publishEvent(new InvoiceRejected(
                TenantContext.require(),
                document.getId(),
                document.getNumber(),
                Objects.requireNonNullElse(document.getSdiMessage(), "")));
    }

    /** Attesa che raddoppia a ogni tentativo, da 15 minuti a 12 ore. */
    private static Duration wait(BillingDocument document) {
        Duration wait = MIN_WAIT.multipliedBy(1L << Math.min(document.getSdiAttempts(), 6));
        return wait.compareTo(MAX_WAIT) > 0 ? MAX_WAIT : wait;
    }

    private BillingDocument lock(UUID id) {
        return documents.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Documento", id));
    }
}
