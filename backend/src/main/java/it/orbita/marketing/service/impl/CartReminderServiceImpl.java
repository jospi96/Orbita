package it.orbita.marketing.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dto.AbandonedCart;
import it.orbita.ecommerce.event.OrderPlaced;
import it.orbita.ecommerce.service.CartRecoveryService;
import it.orbita.marketing.dao.CartReminderRepository;
import it.orbita.marketing.dao.MarketingSettingsRepository;
import it.orbita.marketing.dto.CartReminderPageResponse;
import it.orbita.marketing.dto.CartReminderResponse;
import it.orbita.marketing.entity.CartReminder;
import it.orbita.marketing.entity.MarketingContact;
import it.orbita.marketing.entity.MarketingSettings;
import it.orbita.marketing.model.ContactSource;
import it.orbita.marketing.service.CartReminderService;
import it.orbita.shared.tenancy.TenantStatus;
import it.orbita.shared.tenancy.TenantTransactions;

@Service
@Transactional(readOnly = true)
class CartReminderServiceImpl implements CartReminderService {

    private static final Logger LOG = LoggerFactory.getLogger(CartReminderServiceImpl.class);
    private static final int MAX_PAGE = 100;
    private static final int MAX_CARTS = 200;
    /** Oltre questo ritardo il promemoria non serve piu': attivandolo non si scrive a chi e' passato un mese fa. */
    private static final Duration GRACE = Duration.ofDays(2);
    /** Una persona riceve al massimo una serie di promemoria a settimana. */
    private static final Duration PAUSE = Duration.ofDays(7);
    /** Un ordine entro questo tempo dal promemoria conta come recuperato. */
    private static final Duration ATTRIBUTION = Duration.ofDays(14);

    private final CartReminderRepository reminders;
    private final MarketingSettingsRepository settingsRepository;
    private final MarketingSettingsServiceImpl settings;
    private final CartRecoveryService carts;
    private final ContactRegistryServiceImpl registry;
    private final MarketingMailServiceImpl mails;
    private final TenantTransactions transactions;
    private final TenantStatus tenantStatus;
    private final Clock clock;

    CartReminderServiceImpl(
            CartReminderRepository reminders,
            MarketingSettingsRepository settingsRepository,
            MarketingSettingsServiceImpl settings,
            CartRecoveryService carts,
            ContactRegistryServiceImpl registry,
            MarketingMailServiceImpl mails,
            TenantTransactions transactions,
            TenantStatus tenantStatus,
            Clock clock) {
        this.reminders = reminders;
        this.settingsRepository = settingsRepository;
        this.settings = settings;
        this.carts = carts;
        this.registry = registry;
        this.mails = mails;
        this.transactions = transactions;
        this.tenantStatus = tenantStatus;
        this.clock = clock;
    }

    @Override
    public CartReminderPageResponse search(int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.clamp(size, 1, MAX_PAGE));
        Page<CartReminder> found = reminders.findAllByOrderBySentAtDesc(pageable);
        Object[] month =
                reminders.summary(clock.instant().minus(Duration.ofDays(30))).getFirst();
        return new CartReminderPageResponse(
                found.getContent().stream()
                        .map(CartReminderServiceImpl::toResponse)
                        .toList(),
                found.getTotalElements(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                new CartReminderPageResponse.Summary(
                        ((Number) month[0]).longValue(),
                        ((Number) month[1]).longValue(),
                        ((Number) month[2]).longValue(),
                        (BigDecimal) month[3]));
    }

    /** Ogni carrello nella sua transazione: un errore non ferma gli altri. */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int sendDue() {
        Instant now = clock.instant();
        int sent = 0;
        for (UUID tenantId : transactions.acrossTenants(settingsRepository::tenantsWithCartRecovery)) {
            if (!tenantStatus.isActive(tenantId)) {
                continue;
            }
            for (UUID cartId : transactions.inTenant(tenantId, () -> candidates(now))) {
                try {
                    if (Boolean.TRUE.equals(transactions.inTenant(tenantId, () -> remind(cartId, now)))) {
                        sent++;
                    }
                } catch (RuntimeException e) {
                    LOG.warn("Promemoria del carrello {} non inviato", cartId, e);
                }
            }
        }
        return sent;
    }

    private List<UUID> candidates(Instant now) {
        if (!settings.moduleActive()) {
            return List.of();
        }
        MarketingSettings current = settings.current();
        int first = current.getFirstReminderHours();
        List<UUID> result = new ArrayList<>(idle(first, now));
        if (current.getSecondReminderHours() != null) {
            // Se le due finestre si toccano il secondo passaggio non trova niente da fare.
            idle(current.getSecondReminderHours(), now).stream()
                    .filter(id -> !result.contains(id))
                    .forEach(result::add);
        }
        return result;
    }

    private List<UUID> idle(int hours, Instant now) {
        Instant until = now.minus(Duration.ofHours(hours));
        return carts.idle(until.minus(GRACE), until, MAX_CARTS);
    }

    private boolean remind(UUID cartId, Instant now) {
        Optional<AbandonedCart> found = carts.find(cartId);
        if (found.isEmpty() || !mails.canWrite(found.get().storefrontId())) {
            return false;
        }
        AbandonedCart cart = found.get();
        MarketingSettings current = settings.current();
        int step = nextStep(cart, current, now);
        if (step == 0) {
            return false;
        }
        MarketingContact contact =
                registry.findOrCreate(cart.storefrontId(), cart.email(), cart.language(), ContactSource.CART);
        if (contact.isCartRemindersStopped()) {
            return false;
        }
        contact.nameIfMissing(cart.firstName());
        CartReminder reminder = reminders.save(new CartReminder(
                new CartReminder.Subject(
                        cart.cartId(),
                        cart.storefrontId(),
                        cart.changedAt(),
                        cart.email(),
                        cart.subtotal().amount(),
                        cart.subtotal().currency()),
                step,
                now));
        mails.cartReminder(cart, contact, reminder.getId(), step, step == 2 ? current.getSecondReminderCode() : null);
        return true;
    }

    /** Quale promemoria tocca a questo carrello: 1, 2 o nessuno (0). */
    private int nextStep(AbandonedCart cart, MarketingSettings current, Instant now) {
        Duration idle = Duration.between(cart.changedAt(), now);
        List<CartReminder> sent = reminders.findByCartIdAndCartChangedAt(cart.cartId(), cart.changedAt());
        if (sent.isEmpty()) {
            Duration wait = Duration.ofHours(current.getFirstReminderHours());
            boolean inTime = idle.compareTo(wait) >= 0 && idle.compareTo(wait.plus(GRACE)) <= 0;
            boolean disturbed = reminders.existsByEmailAndSentAtAfter(cart.email(), now.minus(PAUSE));
            return inTime && !disturbed ? 1 : 0;
        }
        Integer secondHours = current.getSecondReminderHours();
        boolean due = sent.size() == 1
                && secondHours != null
                && idle.compareTo(Duration.ofHours(secondHours)) >= 0
                // Mai due di fila, anche se il primo e' partito in ritardo.
                && sent.getFirst().getSentAt().isBefore(now.minus(Duration.ofHours(1)));
        return due ? 2 : 0;
    }

    /** L'evento arriva fuori dalla richiesta: il tenant si prende da li'. */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void orderPlaced(OrderPlaced event) {
        UUID cartId = event.cartId();
        if (cartId == null) {
            return;
        }
        Instant since = clock.instant().minus(ATTRIBUTION);
        transactions.inTenant(event.tenantId(), () -> {
            reminders
                    .findFirstByCartIdAndOrderIdIsNullAndSentAtAfterOrderBySentAtDesc(cartId, since)
                    .ifPresent(reminder ->
                            reminder.recovered(event.orderId(), event.number(), carts.orderTotal(event.orderId())));
            return null;
        });
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void orderCancelled(UUID tenantId, UUID orderId) {
        transactions.inTenant(tenantId, () -> {
            reminders.findByOrderId(orderId).forEach(CartReminder::lost);
            return null;
        });
    }

    private static CartReminderResponse toResponse(CartReminder reminder) {
        return new CartReminderResponse(
                reminder.getId(),
                reminder.getEmail(),
                reminder.getStep(),
                reminder.getCartTotal(),
                reminder.getCurrency(),
                reminder.getSentAt(),
                reminder.getOrderId(),
                reminder.getOrderNumber(),
                reminder.getOrderTotal());
    }
}
