package it.orbita.ecommerce.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.ProductReviewRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dao.ShopSettingsRepository;
import it.orbita.ecommerce.dto.OrderReviewsResponse;
import it.orbita.ecommerce.dto.ReviewPageResponse;
import it.orbita.ecommerce.dto.ReviewResponse;
import it.orbita.ecommerce.dto.ReviewSettingsDto;
import it.orbita.ecommerce.dto.ReviewSubmitRequest;
import it.orbita.ecommerce.dto.ReviewUpdateRequest;
import it.orbita.ecommerce.dto.ShopReview;
import it.orbita.ecommerce.dto.ShopReviewPage;
import it.orbita.ecommerce.entity.OrderCustomer;
import it.orbita.ecommerce.entity.OrderLine;
import it.orbita.ecommerce.entity.ProductReview;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.entity.ShopSettings;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.ReviewStatus;
import it.orbita.ecommerce.service.ReviewService;
import it.orbita.product.dto.PublicProduct;
import it.orbita.product.service.PublicCatalogService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantStatus;
import it.orbita.shared.tenancy.TenantTransactions;
import it.orbita.shared.util.Strings;

@Service
@Transactional(readOnly = true)
class ReviewServiceImpl implements ReviewService {

    private static final Logger LOG = LoggerFactory.getLogger(ReviewServiceImpl.class);
    private static final int MAX_PAGE = 50;
    /** Attivando gli inviti non si scrive a chi ha comprato mesi fa. */
    private static final Duration REQUEST_WINDOW = Duration.ofDays(14);

    private final ProductReviewRepository reviews;
    private final ShopOrderRepository orders;
    private final ShopSettingsRepository settings;
    private final ShopSupportServiceImpl support;
    private final PublicCatalogService catalog;
    private final ShopMessageServiceImpl messages;
    private final TenantTransactions transactions;
    private final TenantStatus tenantStatus;
    private final ActivityLog activities;
    private final Clock clock;

    ReviewServiceImpl(
            ProductReviewRepository reviews,
            ShopOrderRepository orders,
            ShopSettingsRepository settings,
            ShopSupportServiceImpl support,
            PublicCatalogService catalog,
            ShopMessageServiceImpl messages,
            TenantTransactions transactions,
            TenantStatus tenantStatus,
            ActivityLog activities,
            Clock clock) {
        this.reviews = reviews;
        this.orders = orders;
        this.settings = settings;
        this.support = support;
        this.catalog = catalog;
        this.messages = messages;
        this.transactions = transactions;
        this.tenantStatus = tenantStatus;
        this.activities = activities;
        this.clock = clock;
    }

    // --- negozio -------------------------------------------------------------------------------

    @Override
    public ShopReviewPage published(String productCode, int page, int size) {
        PageRequest pageable = pageable(page, size);
        Optional<PublicProduct> product = catalog.findByCode(productCode, "it");
        if (product.isEmpty() || !current().isReviewsEnabled()) {
            return new ShopReviewPage(List.of(), 0, pageable.getPageNumber(), pageable.getPageSize());
        }
        Page<ProductReview> found = reviews.findByProductIdAndStatusOrderByPublishedAtDesc(
                product.get().id(), ReviewStatus.PUBLISHED, pageable);
        return new ShopReviewPage(
                found.getContent().stream().map(ReviewServiceImpl::toShop).toList(),
                found.getTotalElements(),
                pageable.getPageNumber(),
                pageable.getPageSize());
    }

    @Override
    public OrderReviewsResponse ofOrder(String domain, String orderToken) {
        return toResponse(order(domain, orderToken));
    }

    @Override
    @Transactional
    public OrderReviewsResponse submit(String domain, String orderToken, ReviewSubmitRequest request) {
        ShopOrder order = order(domain, orderToken);
        ShopSettings rules = current();
        if (!rules.isReviewsEnabled() || !order.isReviewable()) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.REVIEW_NOT_ALLOWED, "Questo ordine non si puo' ancora recensire");
        }
        PublicProduct product = products(order).stream()
                .filter(candidate -> candidate.code().equals(request.productCode()))
                .findFirst()
                .orElseThrow(() -> new BusinessRuleException(
                        EcommerceErrorCode.REVIEW_NOT_ALLOWED, "Il prodotto non fa parte di questo ordine"));
        boolean already = reviews.findByOrderId(order.getId()).stream()
                .anyMatch(review -> review.getProductId().equals(product.id()));
        if (already) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.REVIEW_NOT_ALLOWED, "Hai gia' recensito questo prodotto");
        }
        String author = Strings.trimToNull(request.author());
        Instant now = clock.instant();
        ProductReview review = new ProductReview(
                order,
                new ProductReview.Product(product.id(), product.code(), product.title()),
                new ProductReview.Text(
                        author == null ? signature(order) : author,
                        request.rating(),
                        Strings.trimToNull(request.title()),
                        Strings.trimToNull(request.body())),
                now);
        if (!rules.isReviewsModerated()) {
            review.publish(now);
        }
        reviews.save(review);
        return toResponse(order);
    }

    private OrderReviewsResponse toResponse(ShopOrder order) {
        ShopSettings rules = current();
        boolean open = rules.isReviewsEnabled() && order.isReviewable();
        Map<UUID, ProductReview> written = reviews.findByOrderId(order.getId()).stream()
                .collect(Collectors.toMap(ProductReview::getProductId, Function.identity()));
        List<OrderReviewsResponse.Item> items = open
                ? products(order).stream()
                        .map(product -> toItem(product, written.get(product.id())))
                        .toList()
                : List.of();
        return new OrderReviewsResponse(open, rules.isReviewsModerated(), signature(order), items);
    }

    private static OrderReviewsResponse.Item toItem(PublicProduct product, @Nullable ProductReview review) {
        String image =
                product.images().isEmpty() ? null : product.images().getFirst().url();
        return new OrderReviewsResponse.Item(
                product.code(),
                product.title(),
                image,
                review == null ? null : review.getRating(),
                review == null ? null : review.getStatus());
    }

    /** Prodotti dell'ordine ancora in catalogo; le righe libere dei preventivi non si recensiscono. */
    private List<PublicProduct> products(ShopOrder order) {
        return order.getLines().stream()
                .filter(line -> line.getVariantId() != null)
                .map(OrderLine::getProductCode)
                .distinct()
                .flatMap(code -> catalog.findByCode(code, order.getLanguage()).stream())
                .toList();
    }

    /** "Anna R.": il cognome intero non si pubblica mai da solo. */
    private static String signature(ShopOrder order) {
        OrderCustomer customer = order.getCustomer();
        String initial = customer.getLastName().isBlank()
                ? ""
                : " " + customer.getLastName().strip().substring(0, 1).toUpperCase(Locale.ROOT) + ".";
        return customer.getFirstName() + initial;
    }

    private ShopOrder order(String domain, String token) {
        Storefront storefront = support.storefront(domain);
        return orders.findByToken(token)
                .filter(order -> order.getStorefrontId().equals(storefront.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Ordine", "***"));
    }

    // --- gestionale ----------------------------------------------------------------------------

    @Override
    public ReviewPageResponse search(@Nullable ReviewStatus status, int page, int size) {
        PageRequest pageable = pageable(page, size);
        Page<ProductReview> found = reviews.search(status, pageable);
        return new ReviewPageResponse(
                found.getContent().stream().map(ReviewServiceImpl::toResponse).toList(),
                found.getTotalElements(),
                pageable.getPageNumber(),
                pageable.getPageSize(),
                reviews.countByStatus(ReviewStatus.PENDING));
    }

    @Override
    @Transactional
    public ReviewResponse update(UUID id, ReviewUpdateRequest request) {
        ProductReview review = find(id);
        if (request.status() == ReviewStatus.PUBLISHED) {
            review.publish(clock.instant());
        } else {
            review.hide(request.status());
        }
        review.replyWith(Strings.trimToNull(request.reply()));
        review.showOnHome(request.showOnHome());
        activities.record("REVIEW_CHANGED", "Recensione di \"" + review.getProductTitle() + "\" " + outcome(review));
        return toResponse(review);
    }

    private static String outcome(ProductReview review) {
        return switch (review.getStatus()) {
            case PENDING -> "rimessa in attesa";
            case PUBLISHED -> "pubblicata";
            case REJECTED -> "rifiutata";
        };
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        ProductReview review = find(id);
        reviews.delete(review);
        activities.record("REVIEW_DELETED", "Recensione di \"" + review.getProductTitle() + "\" eliminata");
    }

    @Override
    public ReviewSettingsDto settings() {
        return toDto(current());
    }

    @Override
    @Transactional
    public ReviewSettingsDto updateSettings(ReviewSettingsDto request) {
        ShopSettings current = current();
        current.updateReviews(request.enabled(), request.moderated(), request.requestDays());
        activities.record("REVIEW_SETTINGS_CHANGED", "Impostazioni delle recensioni modificate");
        return toDto(settings.save(current));
    }

    // --- inviti --------------------------------------------------------------------------------

    /** Ogni ordine nella sua transazione: un errore non ferma gli altri. */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public int requestDue() {
        Instant now = clock.instant();
        int sent = 0;
        for (Object[] row : transactions.acrossTenants(settings::reviewRequests)) {
            UUID tenantId = (UUID) row[0];
            Instant until = now.minus(Duration.ofDays((Integer) row[1]));
            if (!tenantStatus.isActive(tenantId)) {
                continue;
            }
            List<UUID> due = transactions.inTenant(
                    tenantId, () -> orders.toReview(until.minus(REQUEST_WINDOW), until, Limit.of(100)));
            for (UUID orderId : due) {
                try {
                    transactions.inTenant(tenantId, () -> request(orderId, now));
                    sent++;
                } catch (RuntimeException e) {
                    LOG.warn("Invito a recensire non inviato per l'ordine {}", orderId, e);
                }
            }
        }
        return sent;
    }

    private boolean request(UUID orderId, Instant now) {
        ShopOrder order = orders.lockById(orderId).orElseThrow();
        if (order.getReviewRequestedAt() != null) {
            return false;
        }
        order.reviewRequested(now);
        // Chi ha gia' recensito tutto non va disturbato.
        if (reviews.findByOrderId(orderId).size() < products(order).size()) {
            messages.order(order, "review.request");
        }
        return true;
    }

    // --- comuni --------------------------------------------------------------------------------

    private ShopSettings current() {
        return settings.findFirstByOrderByCreatedAtAsc().orElseGet(ShopSettings::new);
    }

    private ProductReview find(UUID id) {
        return reviews.findById(id).orElseThrow(() -> new ResourceNotFoundException("Recensione", id));
    }

    private static PageRequest pageable(int page, int size) {
        return PageRequest.of(Math.max(0, page), Math.clamp(size, 1, MAX_PAGE));
    }

    private static ReviewSettingsDto toDto(ShopSettings settings) {
        return new ReviewSettingsDto(
                settings.isReviewsEnabled(), settings.isReviewsModerated(), settings.getReviewRequestDays());
    }

    private static ShopReview toShop(ProductReview review) {
        return new ShopReview(
                review.getAuthor(),
                review.getRating(),
                review.getTitle(),
                review.getBody(),
                review.getLanguage(),
                Objects.requireNonNull(review.getPublishedAt()),
                review.getReply());
    }

    private static ReviewResponse toResponse(ProductReview review) {
        return new ReviewResponse(
                review.getId(),
                review.getStorefrontId(),
                review.getProductId(),
                review.getProductCode(),
                review.getProductTitle(),
                review.getOrderId(),
                review.getOrderNumber(),
                review.getAuthor(),
                review.getEmail(),
                review.getRating(),
                review.getTitle(),
                review.getBody(),
                review.getLanguage(),
                review.getStatus(),
                review.getReply(),
                review.getSubmittedAt(),
                review.getPublishedAt(),
                review.isShowOnHome());
    }
}
