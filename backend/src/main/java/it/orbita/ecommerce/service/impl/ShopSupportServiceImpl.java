package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import it.orbita.ecommerce.dao.StorefrontDomainRepository;
import it.orbita.ecommerce.dao.StorefrontRepository;
import it.orbita.ecommerce.dto.ShopPrice;
import it.orbita.ecommerce.dto.ShopProduct;
import it.orbita.ecommerce.dto.ShopVariant;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.entity.StorefrontDomain;
import it.orbita.ecommerce.model.AvailabilityStatus;
import it.orbita.ecommerce.service.ExchangeRateService;
import it.orbita.inventory.dto.Availability;
import it.orbita.inventory.service.StockService;
import it.orbita.product.dto.PublicProduct;
import it.orbita.product.dto.PublicVariant;
import it.orbita.shared.exception.ResourceNotFoundException;

/** Parti comuni a vetrina e carrello: insegna del dominio, lingua e valuta, prezzi e disponibilita'. */
@Service
class ShopSupportServiceImpl {

    /** Sotto questa disponibilita' il negozio scrive "ultimi pezzi". */
    static final int LOW_STOCK_LIMIT = 3;

    private final StorefrontRepository storefronts;
    private final StorefrontDomainRepository domains;
    private final ExchangeRateService rates;
    private final StockService stock;

    ShopSupportServiceImpl(
            StorefrontRepository storefronts,
            StorefrontDomainRepository domains,
            ExchangeRateService rates,
            StockService stock) {
        this.storefronts = storefronts;
        this.domains = domains;
        this.rates = rates;
        this.stock = stock;
    }

    /** L'insegna attiva del dominio; se il dominio non e' collegato ma l'azienda ha una sola insegna attiva, quella. */
    Storefront storefront(String domain) {
        Optional<Storefront> byDomain = domains.findByDomain(domain)
                .map(StorefrontDomain::getStorefrontId)
                .flatMap(storefronts::findById)
                .filter(Storefront::isActive);
        if (byDomain.isPresent()) {
            return byDomain.get();
        }
        List<Storefront> active = storefronts.findAllByOrderByNameAsc().stream()
                .filter(Storefront::isActive)
                .toList();
        if (active.size() == 1) {
            return active.getFirst();
        }
        throw new ResourceNotFoundException("Negozio", domain);
    }

    static String language(Storefront storefront, @Nullable String requested) {
        return requested != null && storefront.getLanguages().contains(requested)
                ? requested
                : storefront.getDefaultLanguage();
    }

    static String currency(Storefront storefront, @Nullable String requested) {
        return requested != null && storefront.getCurrencies().contains(requested)
                ? requested
                : storefront.getDefaultCurrency();
    }

    /** Il prezzo fissato a mano per la valuta, altrimenti quello in euro al cambio del giorno. */
    ShopPrice price(PublicVariant variant, String currency) {
        BigDecimal fixed = variant.fixedPrices().get(currency);
        BigDecimal amount = fixed != null ? fixed : rates.convert(variant.price(), currency);
        return new ShopPrice(amount, currency);
    }

    ShopPrice price(BigDecimal euros, String currency) {
        return new ShopPrice(rates.convert(euros, currency), currency);
    }

    BigDecimal toEuros(BigDecimal amount, String currency) {
        return rates.toEuros(amount, currency);
    }

    Map<UUID, AvailabilityStatus> availability(Collection<UUID> variantIds) {
        if (variantIds.isEmpty()) {
            return Map.of();
        }
        return stock.availability(variantIds).stream()
                .collect(Collectors.toMap(Availability::variantId, ShopSupportServiceImpl::status));
    }

    static AvailabilityStatus status(Availability availability) {
        if (availability.available() == null) {
            return AvailabilityStatus.IN_STOCK;
        }
        if (availability.available() <= 0) {
            return availability.allowBackorder() ? AvailabilityStatus.BACKORDER : AvailabilityStatus.OUT_OF_STOCK;
        }
        return availability.available() <= LOW_STOCK_LIMIT ? AvailabilityStatus.LOW_STOCK : AvailabilityStatus.IN_STOCK;
    }

    List<ShopProduct> toShop(List<PublicProduct> products, String currency) {
        Map<UUID, AvailabilityStatus> availability = availability(products.stream()
                .flatMap(product -> product.variants().stream())
                .map(PublicVariant::id)
                .toList());
        return products.stream()
                .map(product -> toShop(product, currency, availability))
                .toList();
    }

    ShopProduct toShop(PublicProduct product, String currency, Map<UUID, AvailabilityStatus> availability) {
        List<ShopVariant> variants = product.variants().stream()
                .map(variant -> new ShopVariant(
                        variant.id(),
                        variant.code(),
                        variant.options(),
                        price(variant, currency),
                        availability.getOrDefault(variant.id(), AvailabilityStatus.OUT_OF_STOCK)))
                .toList();
        ShopPrice from = variants.stream()
                .map(ShopVariant::price)
                .min(Comparator.comparing(ShopPrice::amount))
                .orElse(new ShopPrice(BigDecimal.ZERO, currency));
        return new ShopProduct(
                product.id(),
                product.code(),
                product.title(),
                product.slug(),
                product.description(),
                product.type(),
                product.brand(),
                product.categoryIds(),
                product.images(),
                from,
                variants);
    }

    static <T, K> Map<K, T> indexBy(Collection<T> items, Function<T, K> key) {
        return items.stream().collect(Collectors.toMap(key, Function.identity(), (a, b) -> a));
    }
}
