package it.orbita.ecommerce.service.impl;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.exception.CustomerErrorCode;
import it.orbita.ecommerce.dao.CartRepository;
import it.orbita.ecommerce.dto.CartContactRequest;
import it.orbita.ecommerce.dto.CartCreateRequest;
import it.orbita.ecommerce.dto.CartPreferencesRequest;
import it.orbita.ecommerce.dto.ShopCart;
import it.orbita.ecommerce.dto.ShopCartLine;
import it.orbita.ecommerce.dto.ShopPrice;
import it.orbita.ecommerce.entity.Cart;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.AvailabilityStatus;
import it.orbita.ecommerce.service.ShopCartService;
import it.orbita.inventory.dto.Availability;
import it.orbita.inventory.dto.ReservationResponse;
import it.orbita.inventory.model.ReservationStatus;
import it.orbita.inventory.service.ReservationService;
import it.orbita.inventory.service.StockService;
import it.orbita.product.dto.PublicImage;
import it.orbita.product.dto.PublicProduct;
import it.orbita.product.dto.PublicVariant;
import it.orbita.product.service.PublicCatalogService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.AttemptLimiter;
import it.orbita.shared.util.Strings;

/** Carrello salvato sul server: l'ospite lo ritrova con il token, senza account. */
@Service
@Transactional(readOnly = true)
class ShopCartServiceImpl implements ShopCartService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int MAX_CONTACTS_PER_HOUR = 30;

    private final CartRepository carts;
    private final ShopSupportServiceImpl support;
    private final PublicCatalogService catalog;
    private final StockService stock;
    private final ReservationService reservations;
    private final Clock clock;
    private final AttemptLimiter contactAttempts;

    ShopCartServiceImpl(
            CartRepository carts,
            ShopSupportServiceImpl support,
            PublicCatalogService catalog,
            StockService stock,
            ReservationService reservations,
            Clock clock) {
        this.reservations = reservations;
        this.carts = carts;
        this.support = support;
        this.catalog = catalog;
        this.stock = stock;
        this.clock = clock;
        this.contactAttempts = new AttemptLimiter(Duration.ofHours(1), clock);
    }

    @Override
    @Transactional
    public ShopCart create(String domain, CartCreateRequest request) {
        Storefront storefront = support.storefront(domain);
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        Cart cart = carts.save(new Cart(
                storefront.getId(),
                Base64.getUrlEncoder().withoutPadding().encodeToString(bytes),
                ShopSupportServiceImpl.currency(storefront, request.currency()),
                ShopSupportServiceImpl.language(storefront, request.language()),
                Instant.now(clock)));
        return view(cart);
    }

    @Override
    public ShopCart get(String domain, String token) {
        return view(find(domain, token));
    }

    @Override
    @Transactional
    public ShopCart setLine(String domain, String token, UUID variantId, int quantity) {
        Cart cart = find(domain, token);
        if (quantity > 0) {
            PublicProduct product = catalog.findByVariant(variantId, cart.getLanguage())
                    .orElseThrow(() -> new BusinessRuleException(
                            EcommerceErrorCode.PRODUCT_NOT_AVAILABLE, "L'articolo non e' in vendita nel negozio"));
            Optional<Availability> availability =
                    stock.availability(List.of(variantId)).stream().findFirst();
            if (availability.isEmpty() || !availability.get().canSell(quantity)) {
                throw new BusinessRuleException(
                        EcommerceErrorCode.INSUFFICIENT_STOCK, "Disponibilita' insufficiente per " + product.title());
            }
        }
        cart.setQuantity(variantId, quantity, Instant.now(clock));
        releaseHold(cart);
        return view(cart);
    }

    @Override
    @Transactional
    public ShopCart setPreferences(String domain, String token, CartPreferencesRequest request) {
        Cart cart = find(domain, token);
        Storefront storefront = support.storefront(domain);
        cart.setPreferences(
                ShopSupportServiceImpl.currency(storefront, request.currency()),
                ShopSupportServiceImpl.language(storefront, request.language()),
                Instant.now(clock));
        return view(cart);
    }

    /** Un limite per indirizzo evita che il promemoria serva a scrivere a sconosciuti. */
    @Override
    @Transactional
    public void setContact(String domain, String token, CartContactRequest request, String clientIp) {
        Cart cart = find(domain, token);
        String email = Strings.trimToNull(request.email());
        if (!request.allowed() || email == null) {
            cart.forgetContact();
            return;
        }
        if (contactAttempts.waitFor(clientIp, MAX_CONTACTS_PER_HOUR).isPositive()) {
            throw new BusinessRuleException(
                    CustomerErrorCode.ACCOUNT_TOO_MANY_ATTEMPTS, "Troppe richieste: riprova piu' tardi");
        }
        contactAttempts.record(clientIp);
        cart.allowReminders(email.toLowerCase(Locale.ROOT), Strings.trimToNull(request.firstName()));
    }

    @Override
    @Transactional
    public long deleteExpired() {
        return carts.deleteByExpiresAtBefore(Instant.now(clock));
    }

    /**
     * Passa il carrello dell'ospite all'account che e' entrato, unendolo a quello che l'account aveva
     * gia'. Restituisce il segreto del carrello da usare, nullo se non ce n'e' nessuno.
     */
    @Nullable
    String joinAccount(Storefront storefront, @Nullable String guestToken, UUID accountId) {
        Instant now = Instant.now(clock);
        Optional<Cart> guest = Optional.ofNullable(guestToken)
                .flatMap(carts::findByToken)
                .filter(cart -> cart.getStorefrontId().equals(storefront.getId()) && !cart.isExpired(now))
                // Un carrello gia' di un altro account non si tocca.
                .filter(cart ->
                        cart.getAccountId() == null || cart.getAccountId().equals(accountId));
        Optional<Cart> own = carts.findFirstByAccountIdAndStorefrontIdAndExpiresAtAfterOrderByExpiresAtDesc(
                accountId, storefront.getId(), now);
        if (guest.isEmpty()) {
            return own.map(Cart::getToken).orElse(null);
        }
        Cart cart = guest.get();
        own.filter(other -> !other.getId().equals(cart.getId())).ifPresent(other -> {
            if (!other.getLines().isEmpty()) {
                cart.absorb(other.getLines(), now);
                releaseHold(cart);
            }
            releaseHold(other);
            carts.delete(other);
        });
        cart.assignTo(accountId);
        return cart.getToken();
    }

    /** Cambiato il carrello, la merce prenotata dal checkout torna libera: il checkout la riprenota. */
    private void releaseHold(Cart cart) {
        UUID reservationId = cart.getReservationId();
        if (reservationId == null) {
            return;
        }
        ReservationResponse reservation = reservations.get(reservationId);
        if (reservation.status() == ReservationStatus.ACTIVE) {
            reservations.release(reservationId);
        }
        cart.holdWith(null);
    }

    private Cart find(String domain, String token) {
        Storefront storefront = support.storefront(domain);
        Cart cart = carts.findByToken(token)
                .filter(found -> found.getStorefrontId().equals(storefront.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Carrello", "***"));
        if (cart.isExpired(Instant.now(clock))) {
            throw new BusinessRuleException(EcommerceErrorCode.CART_EXPIRED, "Il carrello e' scaduto");
        }
        return cart;
    }

    /** Righe con i prezzi di oggi; gli articoli non piu' in vendita non compaiono (restano da togliere). */
    ShopCart view(Cart cart) {
        List<ShopCartLine> lines = new ArrayList<>();
        Map<UUID, AvailabilityStatus> availability =
                support.availability(cart.getLines().keySet());
        int items = 0;
        java.math.BigDecimal subtotal = java.math.BigDecimal.ZERO;
        for (Map.Entry<UUID, Integer> entry : cart.getLines().entrySet()) {
            Optional<PublicProduct> found = catalog.findByVariant(entry.getKey(), cart.getLanguage());
            if (found.isEmpty()) {
                continue;
            }
            PublicProduct product = found.get();
            PublicVariant variant = product.variants().stream()
                    .filter(v -> v.id().equals(entry.getKey()))
                    .findFirst()
                    .orElseThrow();
            ShopPrice unit = support.price(variant, cart.getCurrency());
            ShopPrice total = new ShopPrice(
                    unit.amount().multiply(java.math.BigDecimal.valueOf(entry.getValue())), cart.getCurrency());
            String image = product.images().stream()
                    .filter(i -> variant.id().equals(i.variantId()))
                    .findFirst()
                    .or(() -> product.images().stream()
                            .filter(i -> i.variantId() == null)
                            .findFirst())
                    .map(PublicImage::url)
                    .orElse(null);
            lines.add(new ShopCartLine(
                    variant.id(),
                    product.code(),
                    product.title(),
                    product.slug(),
                    variant.code(),
                    variant.options(),
                    image,
                    entry.getValue(),
                    unit,
                    total,
                    availability.getOrDefault(variant.id(), AvailabilityStatus.OUT_OF_STOCK)));
            items += entry.getValue();
            subtotal = subtotal.add(total.amount());
        }
        return new ShopCart(
                cart.getToken(),
                cart.getCurrency(),
                cart.getLanguage(),
                cart.getExpiresAt(),
                items,
                lines,
                new ShopPrice(subtotal, cart.getCurrency()));
    }
}
