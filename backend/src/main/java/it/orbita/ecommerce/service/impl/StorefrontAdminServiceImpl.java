package it.orbita.ecommerce.service.impl;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.appearance.dto.MediaUpload;
import it.orbita.appearance.model.MediaKind;
import it.orbita.appearance.service.MediaService;
import it.orbita.ecommerce.dao.StorefrontDomainRepository;
import it.orbita.ecommerce.dao.StorefrontRepository;
import it.orbita.ecommerce.dto.StorefrontRequest;
import it.orbita.ecommerce.dto.StorefrontResponse;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.entity.StorefrontDomain;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.service.ExchangeRateService;
import it.orbita.ecommerce.service.StorefrontAdminService;
import it.orbita.product.service.CatalogSettingsService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.web.ApiPaths;

/** Insegne: lingue entro quelle del catalogo, valute entro quelle di cui si conosce il cambio. */
@Service
@Transactional(readOnly = true)
class StorefrontAdminServiceImpl implements StorefrontAdminService {

    private static final Pattern DOMAIN =
            Pattern.compile("(?=.{1,253}$)([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)*[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?");

    private final StorefrontRepository storefronts;
    private final StorefrontDomainRepository domains;
    private final StorefrontDomainLookupServiceImpl lookup;
    private final CatalogSettingsService catalog;
    private final ExchangeRateService rates;
    private final ActivityLog activities;
    private final MediaService media;

    StorefrontAdminServiceImpl(
            StorefrontRepository storefronts,
            StorefrontDomainRepository domains,
            StorefrontDomainLookupServiceImpl lookup,
            CatalogSettingsService catalog,
            ExchangeRateService rates,
            MediaService media,
            ActivityLog activities) {
        this.storefronts = storefronts;
        this.domains = domains;
        this.lookup = lookup;
        this.catalog = catalog;
        this.rates = rates;
        this.media = media;
        this.activities = activities;
    }

    @Override
    public List<StorefrontResponse> list() {
        return storefronts.findAllByOrderByNameAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public StorefrontResponse get(UUID id) {
        return toResponse(find(id));
    }

    @Override
    @Transactional
    public StorefrontResponse create(StorefrontRequest request) {
        requireUniqueName(request.name(), null);
        validateLocale(request);
        Storefront storefront = new Storefront(
                request.name(),
                request.defaultLanguage(),
                request.languages(),
                request.defaultCurrency(),
                request.currencies());
        apply(storefront, request);
        activities.record("STOREFRONT_CREATED", "Insegna " + request.name() + " creata");
        return toResponse(storefronts.save(storefront));
    }

    @Override
    @Transactional
    public StorefrontResponse update(UUID id, StorefrontRequest request) {
        Storefront storefront = find(id);
        requireUniqueName(request.name(), id);
        validateLocale(request);
        storefront.setLocale(
                request.defaultLanguage(), request.languages(), request.defaultCurrency(), request.currencies());
        apply(storefront, request);
        activities.record("STOREFRONT_CHANGED", "Insegna " + request.name() + " modificata");
        return toResponse(storefront);
    }

    @Override
    @Transactional
    public StorefrontResponse addDomain(UUID id, String domain) {
        Storefront storefront = find(id);
        String normalized = normalize(domain);
        if (lookup.isTaken(normalized)) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.DOMAIN_TAKEN, "Il dominio " + normalized + " e' gia' collegato a un'insegna");
        }
        domains.save(new StorefrontDomain(id, normalized));
        activities.record("STOREFRONT_DOMAIN_ADDED", "Dominio " + normalized + " aggiunto a " + storefront.getName());
        return toResponse(storefront);
    }

    @Override
    @Transactional
    public StorefrontResponse removeDomain(UUID id, String domain) {
        Storefront storefront = find(id);
        domains.findByDomain(normalize(domain))
                .filter(found -> found.getStorefrontId().equals(id))
                .ifPresent(domains::delete);
        activities.record("STOREFRONT_DOMAIN_REMOVED", "Dominio " + domain + " tolto da " + storefront.getName());
        return toResponse(storefront);
    }

    @Override
    @Transactional
    public StorefrontResponse changeHeroImage(UUID id, @Nullable String filename, byte[] bytes) {
        Storefront storefront = find(id);
        UUID mediaId = media.upload(new MediaUpload(MediaKind.COVER, TenantContext.require(), filename, bytes))
                .id();
        storefront.changeHeroImage(mediaId);
        return toResponse(storefront);
    }

    @Override
    @Transactional
    public StorefrontResponse removeHeroImage(UUID id) {
        Storefront storefront = find(id);
        storefront.changeHeroImage(null);
        return toResponse(storefront);
    }

    static @Nullable String mediaUrl(@Nullable UUID mediaId) {
        return mediaId == null ? null : ApiPaths.MEDIA + "/" + mediaId;
    }

    private static void apply(Storefront storefront, StorefrontRequest request) {
        storefront.rename(request.name(), request.active(), request.basePath());
        storefront.updateFooter(
                request.companyName(),
                request.vatId(),
                request.address(),
                request.email(),
                request.phone(),
                request.footerText());
    }

    private void validateLocale(StorefrontRequest request) {
        var enabled = catalog.get().languages();
        request.languages().forEach(language -> {
            if (!enabled.contains(language)) {
                throw new BusinessRuleException(
                        EcommerceErrorCode.LANGUAGE_NOT_ENABLED,
                        "La lingua " + language + " non e' attiva nel catalogo");
            }
        });
        if (!request.languages().contains(request.defaultLanguage())) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.LANGUAGE_NOT_ENABLED, "La lingua predefinita deve essere tra quelle attive");
        }
        request.currencies().forEach(currency -> {
            if (!rates.supports(currency)) {
                throw new BusinessRuleException(
                        EcommerceErrorCode.CURRENCY_NOT_AVAILABLE, "Non c'e' un cambio per la valuta " + currency);
            }
        });
        if (!request.currencies().contains(request.defaultCurrency())) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.CURRENCY_NOT_AVAILABLE, "La valuta predefinita deve essere tra quelle attive");
        }
    }

    private void requireUniqueName(String name, UUID currentId) {
        storefronts
                .findByNameIgnoreCase(name.trim())
                .filter(existing -> !existing.getId().equals(currentId))
                .ifPresent(existing -> {
                    throw new BusinessRuleException(
                            EcommerceErrorCode.DUPLICATE_NAME, "Esiste gia' l'insegna " + existing.getName());
                });
    }

    /** Toglie schema, percorso, porta e punto finale: resta solo il nome del dominio, in minuscolo. */
    static String normalize(String input) {
        String domain = input.trim().toLowerCase(Locale.ROOT).replaceFirst("^[a-z]+://", "");
        domain = domain.replaceFirst("[/?#].*$", "").replaceFirst(":\\d+$", "").replaceFirst("\\.$", "");
        if (!DOMAIN.matcher(domain).matches()) {
            throw new BusinessRuleException(EcommerceErrorCode.INVALID_DOMAIN, "Dominio non valido: " + input);
        }
        return domain;
    }

    private Storefront find(UUID id) {
        return storefronts.findById(id).orElseThrow(() -> new ResourceNotFoundException("Insegna", id));
    }

    private StorefrontResponse toResponse(Storefront s) {
        return new StorefrontResponse(
                s.getId(),
                s.getName(),
                s.isActive(),
                s.getBasePath(),
                s.getDefaultLanguage(),
                s.getLanguages(),
                s.getDefaultCurrency(),
                s.getCurrencies(),
                s.getCompanyName(),
                s.getVatId(),
                s.getAddress(),
                s.getEmail(),
                s.getPhone(),
                s.getFooterText(),
                mediaUrl(s.getHeroMediaId()),
                domains.findByStorefrontIdOrderByDomainAsc(s.getId()).stream()
                        .map(StorefrontDomain::getDomain)
                        .toList());
    }
}
