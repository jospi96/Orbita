package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.QuoteRepository;
import it.orbita.ecommerce.dao.ShopSettingsRepository;
import it.orbita.ecommerce.dao.StorefrontRepository;
import it.orbita.ecommerce.dto.QuoteArticle;
import it.orbita.ecommerce.dto.QuoteLineRequest;
import it.orbita.ecommerce.dto.QuoteLineResponse;
import it.orbita.ecommerce.dto.QuotePageResponse;
import it.orbita.ecommerce.dto.QuoteRequest;
import it.orbita.ecommerce.dto.QuoteResponse;
import it.orbita.ecommerce.dto.QuoteSettingsDto;
import it.orbita.ecommerce.dto.QuoteSummaryResponse;
import it.orbita.ecommerce.entity.OrderCustomer;
import it.orbita.ecommerce.entity.Quote;
import it.orbita.ecommerce.entity.QuoteLine;
import it.orbita.ecommerce.entity.ShopSettings;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.QuoteStatus;
import it.orbita.ecommerce.service.QuoteService;
import it.orbita.inventory.dto.Availability;
import it.orbita.inventory.service.StockService;
import it.orbita.product.dto.VariantSummary;
import it.orbita.product.model.ProductType;
import it.orbita.product.service.VariantLookupService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Strings;

/** Preventivi nel back office: righe del catalogo o libere, con i prezzi decisi dall'operatore. */
@Service
@Transactional(readOnly = true)
class QuoteServiceImpl implements QuoteService {

    /** Le date di validita' sono giorni italiani. */
    static final ZoneId ZONE = ZoneId.of("Europe/Rome");

    private static final int MAX_PAGE_SIZE = 100;
    private static final int ARTICLES = 20;

    private final QuoteRepository quotes;
    private final StorefrontRepository storefronts;
    private final ShopSettingsRepository settings;
    private final ShopNumberServiceImpl numbers;
    private final VariantLookupService variants;
    private final StockService stock;
    private final ShopSupportServiceImpl support;
    private final ShopMessageServiceImpl messages;
    private final ActivityLog activities;
    private final Clock clock;

    QuoteServiceImpl(
            QuoteRepository quotes,
            StorefrontRepository storefronts,
            ShopSettingsRepository settings,
            ShopNumberServiceImpl numbers,
            VariantLookupService variants,
            StockService stock,
            ShopSupportServiceImpl support,
            ShopMessageServiceImpl messages,
            ActivityLog activities,
            Clock clock) {
        this.quotes = quotes;
        this.storefronts = storefronts;
        this.settings = settings;
        this.numbers = numbers;
        this.variants = variants;
        this.stock = stock;
        this.support = support;
        this.messages = messages;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public QuotePageResponse search(@Nullable QuoteStatus status, @Nullable String q, int page, int size) {
        int safeSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        String like = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        Page<Quote> found = quotes.search(status, like, PageRequest.of(Math.max(page, 0), safeSize));
        return new QuotePageResponse(
                found.getContent().stream().map(this::toSummary).toList(),
                found.getTotalElements(),
                found.getNumber(),
                safeSize);
    }

    @Override
    public QuoteResponse get(UUID id) {
        return toResponse(quotes.findById(id).orElseThrow(() -> new ResourceNotFoundException("Preventivo", id)));
    }

    @Override
    @Transactional
    public QuoteResponse create(QuoteRequest request) {
        Quote.Content content = content(request);
        String number = numbers.nextQuote();
        activities.record("QUOTE_CREATED", "Preventivo " + number + " creato");
        return toResponse(
                quotes.save(new Quote(number, OrderPlacementServiceImpl.randomToken(), content, clock.instant())));
    }

    @Override
    @Transactional
    public QuoteResponse update(UUID id, QuoteRequest request) {
        Quote quote = lock(id);
        quote.update(content(request));
        activities.record("QUOTE_CHANGED", "Preventivo " + quote.getNumber() + " modificato");
        return toResponse(quote);
    }

    @Override
    @Transactional
    public QuoteResponse send(UUID id) {
        Quote quote = lock(id);
        quote.send(today(), clock.instant());
        messages.quote(quote);
        activities.record("QUOTE_SENT", "Preventivo " + quote.getNumber() + " inviato al cliente");
        return toResponse(quote);
    }

    @Override
    @Transactional
    public QuoteResponse cancel(UUID id) {
        Quote quote = lock(id);
        quote.cancel();
        activities.record("QUOTE_CANCELLED", "Preventivo " + quote.getNumber() + " annullato");
        return toResponse(quote);
    }

    @Override
    public List<QuoteArticle> articles(@Nullable String q, String currency) {
        List<VariantSummary> found = variants.search(q, 0, ARTICLES).items().stream()
                .filter(VariantSummary::active)
                .toList();
        List<UUID> ids = found.stream().map(VariantSummary::id).toList();
        Map<UUID, Availability> available =
                ShopSupportServiceImpl.indexBy(stock.availability(ids), Availability::variantId);
        Map<UUID, BigDecimal> costs = stock.averageCosts(ids);
        return found.stream()
                .map(variant -> {
                    Availability pieces = available.get(variant.id());
                    BigDecimal fixed = variant.fixedPrices().get(currency);
                    return new QuoteArticle(
                            variant.id(),
                            variant.code(),
                            variant.title(),
                            variant.label(),
                            fixed != null
                                    ? fixed
                                    : support.price(variant.price(), currency).amount(),
                            variant.vatRate(),
                            variant.productType() == ProductType.PHYSICAL,
                            pieces == null ? null : pieces.available(),
                            costs.get(variant.id()));
                })
                .toList();
    }

    @Override
    public QuoteSettingsDto settings() {
        ShopSettings current = current();
        return new QuoteSettingsDto(current.getQuoteValidDays(), current.getQuotePaymentMode());
    }

    @Override
    @Transactional
    public QuoteSettingsDto updateSettings(QuoteSettingsDto request) {
        ShopSettings current = current();
        current.updateQuotes(request.validDays(), request.paymentMode());
        settings.save(current);
        activities.record("QUOTE_SETTINGS_CHANGED", "Impostazioni dei preventivi modificate");
        return request;
    }

    // --- contenuto -----------------------------------------------------------------------------

    private Quote.Content content(QuoteRequest request) {
        Storefront storefront = storefronts
                .findById(request.storefrontId())
                .orElseThrow(() -> new ResourceNotFoundException("Insegna", request.storefrontId()));
        if (!storefront.getLanguages().contains(request.language())) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.LANGUAGE_NOT_ENABLED, "L'insegna non ha la lingua " + request.language());
        }
        if (!storefront.getCurrencies().contains(request.currency())) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.CURRENCY_NOT_AVAILABLE, "L'insegna non ha la valuta " + request.currency());
        }
        List<QuoteLine> lines = lines(request.lines());
        BigDecimal total = lines.stream()
                .map(line -> line.getLineTotal().add(line.getShipping()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.signum() == 0) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_QUOTE, "Il totale del preventivo deve essere maggiore di zero");
        }
        return new Quote.Content(
                storefront.getId(),
                request.language(),
                request.currency(),
                new OrderCustomer(
                        request.email().trim().toLowerCase(Locale.ROOT),
                        request.firstName().trim(),
                        request.lastName().trim(),
                        Strings.trimToNull(request.phone())),
                request.validUntil(),
                request.paymentMode(),
                Strings.trimToNull(request.customerMessage()),
                Strings.trimToNull(request.internalNote()),
                lines);
    }

    private List<QuoteLine> lines(List<QuoteLineRequest> requested) {
        Map<UUID, VariantSummary> catalog = ShopSupportServiceImpl.indexBy(
                variants.find(requested.stream()
                        .map(QuoteLineRequest::variantId)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet())),
                VariantSummary::id);
        return requested.stream()
                .map(line -> new QuoteLine(
                        article(line, catalog),
                        line.quantity(),
                        new QuoteLine.Terms(
                                line.listPrice(),
                                line.discountPercent(),
                                line.shipping(),
                                line.toOrder(),
                                line.unitCost())))
                .toList();
    }

    private static QuoteLine.Article article(QuoteLineRequest line, Map<UUID, VariantSummary> catalog) {
        String title = line.title().trim();
        String label = Strings.trimToNull(line.label());
        if (line.variantId() == null) {
            String code = line.code() == null ? "" : line.code().trim();
            return new QuoteLine.Article(null, code, code, title, label, line.vatRate(), line.physical());
        }
        VariantSummary variant = catalog.get(line.variantId());
        if (variant == null || !variant.active()) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.PRODUCT_NOT_AVAILABLE, "\"" + title + "\" non e' piu' nel catalogo");
        }
        return new QuoteLine.Article(
                variant.id(),
                variant.productCode(),
                variant.code(),
                title,
                label,
                variant.vatRate(),
                variant.productType() == ProductType.PHYSICAL);
    }

    // --- supporto ------------------------------------------------------------------------------

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ZONE);
    }

    private Quote lock(UUID id) {
        return quotes.lockById(id).orElseThrow(() -> new ResourceNotFoundException("Preventivo", id));
    }

    private ShopSettings current() {
        return settings.findFirstByOrderByCreatedAtAsc().orElseGet(ShopSettings::new);
    }

    private QuoteSummaryResponse toSummary(Quote quote) {
        return new QuoteSummaryResponse(
                quote.getId(),
                quote.getNumber(),
                quote.getStatus(),
                quote.isExpired(today()),
                quote.getExtensionAskedAt() != null,
                quote.getIssuedAt(),
                quote.getValidUntil(),
                quote.getCustomer().getFirstName() + " " + quote.getCustomer().getLastName(),
                quote.getCustomer().getEmail(),
                quote.getSubtotal().add(quote.getShipping()),
                quote.getCurrency(),
                quote.getOrderNumber());
    }

    private QuoteResponse toResponse(Quote quote) {
        OrderCustomer customer = quote.getCustomer();
        return new QuoteResponse(
                quote.getId(),
                quote.getNumber(),
                quote.getToken(),
                messages.quoteUrl(quote).orElse(null),
                quote.getStatus(),
                quote.isExpired(today()),
                quote.getStorefrontId(),
                quote.getLanguage(),
                quote.getCurrency(),
                customer.getEmail(),
                customer.getFirstName(),
                customer.getLastName(),
                customer.getPhone(),
                quote.getValidUntil(),
                quote.getPaymentMode(),
                quote.getCustomerMessage(),
                quote.getInternalNote(),
                quote.getIssuedAt(),
                quote.getSentAt(),
                quote.getAcceptedAt(),
                quote.getExtensionAskedAt(),
                quote.getExtensionNote(),
                quote.getOrderId(),
                quote.getOrderNumber(),
                quote.getLines().stream()
                        .map(line -> new QuoteLineResponse(
                                line.getVariantId(),
                                line.getVariantCode(),
                                line.getTitle(),
                                line.getLabel(),
                                line.getQuantity(),
                                line.getListPrice(),
                                line.getDiscountPercent(),
                                line.getUnitPrice(),
                                line.getLineTotal(),
                                line.getShipping(),
                                line.getVatRate(),
                                line.isPhysical(),
                                line.isToOrder(),
                                line.getUnitCost()))
                        .toList(),
                quote.getSubtotal(),
                quote.getShipping(),
                quote.getSubtotal().add(quote.getShipping()));
    }
}
