package it.orbita.marketplace.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dto.MarketplaceOrder;
import it.orbita.marketplace.channel.ChannelItem;
import it.orbita.marketplace.channel.ListingChannel;
import it.orbita.marketplace.channel.ListingRef;
import it.orbita.marketplace.dao.ChannelSetupRepository;
import it.orbita.marketplace.dao.ListingRepository;
import it.orbita.marketplace.entity.ChannelSetup;
import it.orbita.marketplace.entity.Listing;
import it.orbita.marketplace.exception.ChannelException;
import it.orbita.marketplace.model.ListingStatus;
import it.orbita.marketplace.service.MarketplaceSyncService;
import it.orbita.product.dto.VariantSummary;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.tenancy.TenantStatus;
import it.orbita.shared.tenancy.TenantTransactions;

/**
 * Un giro per canale: prima gli ordini, che scaricano il magazzino, poi prezzi e quantita' degli annunci
 * gia' pubblicati, infine gli annunci da togliere e quelli da pubblicare. Le chiamate al canale stanno
 * fuori dalle transazioni e ogni esito si salva subito, cosi' un'interruzione non fa perdere niente.
 */
@Service
@Transactional(readOnly = true)
class MarketplaceSyncServiceImpl implements MarketplaceSyncService {

    private static final Logger LOG = LoggerFactory.getLogger(MarketplaceSyncServiceImpl.class);
    private static final Duration EVERY = Duration.ofMinutes(5);
    /** Le ultime vendite si rileggono: un canale puo' mostrarle con qualche minuto di ritardo. */
    private static final Duration OVERLAP = Duration.ofMinutes(30);

    private static final Duration RETRY_REFUSED = Duration.ofHours(6);
    /** Schede per giro: il resto passa a quello dopo, senza bloccare gli altri canali. */
    private static final int MAX_PUBLISHED = 50;

    private static final int MAX_SKU = 40;

    private final ChannelSetupRepository setups;
    private final ListingRepository listings;
    private final ChannelRegistryServiceImpl channels;
    private final ChannelCatalogServiceImpl catalog;
    private final MarketplaceSalesServiceImpl sales;
    private final TenantTransactions transactions;
    private final TenantStatus tenantStatus;
    private final Clock clock;

    /** Cosa c'e' da fare su un canale, deciso con i dati di adesso. */
    private record Plan(List<Task> updates, List<Task> publications, List<Removal> removals) {}

    private record Task(UUID listingId, ChannelItem item, ListingRef known) {}

    private record Removal(UUID listingId, String sku, ListingRef known, boolean online) {}

    /** Il canale di un'azienda, con le sue credenziali. */
    private record Target(
            UUID tenantId,
            UUID setupId,
            UUID storefrontId,
            ListingChannel channel,
            Map<String, String> configuration,
            Instant salesSince) {}

    MarketplaceSyncServiceImpl(
            ChannelSetupRepository setups,
            ListingRepository listings,
            ChannelRegistryServiceImpl channels,
            ChannelCatalogServiceImpl catalog,
            MarketplaceSalesServiceImpl sales,
            TenantTransactions transactions,
            TenantStatus tenantStatus,
            Clock clock) {
        this.setups = setups;
        this.listings = listings;
        this.channels = channels;
        this.catalog = catalog;
        this.sales = sales;
        this.transactions = transactions;
        this.tenantStatus = tenantStatus;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int syncDue() {
        Instant before = clock.instant().minus(EVERY);
        int synced = 0;
        for (Object[] row : transactions.acrossTenants(() -> setups.due(channels.listingCodes(), before))) {
            UUID tenantId = (UUID) row[0];
            UUID setupId = (UUID) row[1];
            if (!tenantStatus.isActive(tenantId)) {
                continue;
            }
            Optional<Target> target = transactions.inTenant(tenantId, () -> target(tenantId, setupId));
            if (target.isPresent()) {
                sync(target.get());
                synced++;
            }
        }
        return synced;
    }

    private Optional<Target> target(UUID tenantId, UUID setupId) {
        ChannelSetup setup = setups.findById(setupId).orElseThrow();
        Instant now = clock.instant();
        return channels.configuration(setup.getCode()).map(configuration -> {
            setup.startSales(now);
            Instant checked = setup.getSalesCheckedAt();
            Instant since = checked == null ? Objects.requireNonNull(setup.getSalesFrom()) : checked.minus(OVERLAP);
            return new Target(
                    tenantId,
                    setupId,
                    Objects.requireNonNull(setup.getStorefrontId()),
                    (ListingChannel) channels.get(setup.getCode()),
                    configuration,
                    since);
        });
    }

    private void sync(Target target) {
        String error = null;
        try {
            String lost = importOrders(target);
            String refused = push(target, transactions.inTenant(target.tenantId(), () -> plan(target.setupId())));
            error = lost == null ? refused : lost;
        } catch (ChannelException e) {
            error = e.getMessage();
        } catch (RuntimeException e) {
            LOG.warn("Canale {} non allineato", target.setupId(), e);
            error = "Allineamento interrotto: riprovo al prossimo giro";
        }
        String outcome = error;
        transactions.inTenant(target.tenantId(), () -> {
            setups.findById(target.setupId()).orElseThrow().synced(outcome, clock.instant());
            return null;
        });
    }

    /**
     * Un ordine che non si riesce a registrare non ferma gli altri: si rilegge tutto al giro dopo.
     *
     * @return la segnalazione per l'azienda, o nullo se e' andato tutto bene
     */
    private @Nullable String importOrders(Target target) {
        Instant started = clock.instant();
        List<MarketplaceOrder> orders = target.channel().orders(target.salesSince(), target.configuration());
        Instant from = transactions.inTenant(
                target.tenantId(),
                () -> setups.findById(target.setupId()).orElseThrow().getSalesFrom());
        String lost = null;
        for (MarketplaceOrder order : orders) {
            // Gli ordini di prima dell'attivazione erano gia' stati gestiti altrove.
            if (from != null && order.orderedAt().isBefore(from)) {
                continue;
            }
            try {
                sales.register(target.tenantId(), target.setupId(), target.storefrontId(), target.channel(), order);
            } catch (RuntimeException e) {
                LOG.warn("Ordine {} del canale {} non registrato", order.orderId(), target.setupId(), e);
                lost = "Ordine " + order.orderId() + " non registrato"
                        + (e instanceof OrbitaException ? ": " + e.getMessage() : "");
            }
        }
        if (lost == null) {
            transactions.inTenant(target.tenantId(), () -> {
                setups.findById(target.setupId()).orElseThrow().salesChecked(started);
                return null;
            });
        }
        return lost;
    }

    /** Confronta quello che si vuole vendere con quello che il canale conosce. */
    private Plan plan(UUID setupId) {
        ChannelSetup setup = setups.findById(setupId).orElseThrow();
        Map<UUID, Listing> known = listings.findByChannelId(setupId).stream()
                .collect(Collectors.toMap(Listing::getVariantId, Function.identity()));
        Set<String> skus = known.values().stream().map(Listing::getSku).collect(Collectors.toCollection(HashSet::new));
        List<ChannelItem> items = catalog.items(setup, variant -> {
            Listing listing = known.get(variant.id());
            return listing == null ? newSku(variant, skus) : listing.getSku();
        });
        Plan plan = new Plan(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        Set<UUID> wanted = new HashSet<>();
        for (ChannelItem item : items) {
            wanted.add(item.variantId());
            Listing listing = known.get(item.variantId());
            if (listing == null) {
                listing = listings.save(new Listing(setupId, item.variantId(), item.sku(), item.titleWithOptions(255)));
            } else {
                listing.rename(item.titleWithOptions(255));
            }
            decide(plan, listing, item);
        }
        known.values().stream()
                .filter(listing -> !wanted.contains(listing.getVariantId()))
                .map(listing -> new Removal(listing.getId(), listing.getSku(), ref(listing), listing.isOnline()))
                .forEach(plan.removals()::add);
        return plan;
    }

    private void decide(Plan plan, Listing listing, ChannelItem item) {
        Task task = new Task(listing.getId(), item, ref(listing));
        if (needsPublication(listing, item)) {
            // Un articolo esaurito si pubblica quando torna disponibile.
            if (item.quantity() > 0 && plan.publications().size() < MAX_PUBLISHED) {
                plan.publications().add(task);
            }
        }
        if (listing.isOnline() && !listing.offers(item.quantity(), item.price())) {
            plan.updates().add(task);
        }
    }

    private boolean needsPublication(Listing listing, ChannelItem item) {
        boolean sameContent = item.fingerprint().equals(listing.getFingerprint());
        if (listing.getStatus() == ListingStatus.PUBLISHED) {
            return !sameContent;
        }
        Instant tried = listing.getSyncedAt();
        boolean justRefused = listing.getStatus() == ListingStatus.ERROR
                && sameContent
                && tried != null
                && tried.isAfter(clock.instant().minus(RETRY_REFUSED));
        return !justRefused;
    }

    /** Codice leggibile se si puo': i canali vogliono solo lettere e cifre, e codici tutti diversi. */
    private static String newSku(VariantSummary variant, Set<String> used) {
        String code = variant.code().replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);
        if (code.isEmpty() || code.length() > MAX_SKU || !used.add(code)) {
            code = "ORB" + variant.id().toString().replace("-", "").toUpperCase(Locale.ROOT);
            used.add(code);
        }
        return code;
    }

    private static ListingRef ref(Listing listing) {
        return new ListingRef(listing.getExternalId(), listing.getExternalOfferId());
    }

    /**
     * Le quantita' passano per prime: e' li' che si rischia di vendere merce finita. Un articolo rifiutato
     * non ferma gli altri; un canale che non risponde si', e si riprova al giro dopo.
     *
     * @return il primo errore, o nullo se e' andato tutto bene
     */
    private @Nullable String push(Target target, Plan plan) {
        int refused = 0;
        for (Task task : plan.updates()) {
            refused += attempt(
                    target,
                    task,
                    () -> {
                        target.channel().updateOffer(task.item(), task.known(), target.configuration());
                        return task.known();
                    },
                    false);
        }
        for (Removal removal : plan.removals()) {
            refused += withdraw(target, removal);
        }
        for (Task task : plan.publications()) {
            refused += attempt(
                    target,
                    task,
                    () -> target.channel().publish(task.item(), task.known(), target.configuration()),
                    true);
        }
        return refused == 0
                ? null
                : refused == 1 ? "Un articolo è stato rifiutato" : refused + " articoli sono stati rifiutati";
    }

    /** @return 1 se il canale ha rifiutato l'articolo, 0 se l'ha accettato */
    private int attempt(Target target, Task task, Supplier<ListingRef> call, boolean content) {
        ChannelItem item = task.item();
        try {
            ListingRef ref = call.get();
            save(target, task.listingId(), listing -> {
                if (content) {
                    listing.published(ref.id(), ref.offerId(), item.fingerprint());
                }
                listing.offered(item.quantity(), item.price(), clock.instant());
            });
            return 0;
        } catch (ChannelException e) {
            if (e.isUnavailable()) {
                throw e;
            }
            save(
                    target,
                    task.listingId(),
                    listing -> listing.failed(String.valueOf(e.getMessage()), item.fingerprint(), clock.instant()));
            return 1;
        }
    }

    private int withdraw(Target target, Removal removal) {
        try {
            if (removal.online()) {
                target.channel().withdraw(removal.sku(), removal.known(), target.configuration());
            }
            transactions.inTenant(target.tenantId(), () -> {
                listings.deleteById(removal.listingId());
                return null;
            });
            return 0;
        } catch (ChannelException e) {
            if (e.isUnavailable()) {
                throw e;
            }
            save(
                    target,
                    removal.listingId(),
                    listing -> listing.failed("Annuncio da togliere a mano. " + e.getMessage(), "", clock.instant()));
            return 1;
        }
    }

    private void save(Target target, UUID listingId, Consumer<Listing> change) {
        transactions.inTenant(target.tenantId(), () -> {
            listings.findById(listingId).ifPresent(change);
            return null;
        });
    }
}
