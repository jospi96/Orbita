package it.orbita.billing.service.impl;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.billing.dao.BillingDocumentRepository;
import it.orbita.billing.dao.BillingSettingsRepository;
import it.orbita.billing.dao.DocumentSeriesRepository;
import it.orbita.billing.dto.BillingSettingsDto;
import it.orbita.billing.dto.BillingSettingsResponse;
import it.orbita.billing.dto.SellerDto;
import it.orbita.billing.dto.SeriesRequest;
import it.orbita.billing.dto.SeriesResponse;
import it.orbita.billing.entity.BillingSettings;
import it.orbita.billing.entity.DocumentSeries;
import it.orbita.billing.entity.Seller;
import it.orbita.billing.exception.BillingErrorCode;
import it.orbita.billing.model.DocumentType;
import it.orbita.billing.service.BillingSettingsService;
import it.orbita.extension.dto.ExtensionResponse;
import it.orbita.extension.dto.UpdateExtensionRequest;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.Ibans;
import it.orbita.shared.util.Strings;
import it.orbita.shared.util.TaxIds;

@Service
@Transactional(readOnly = true)
class BillingSettingsServiceImpl implements BillingSettingsService {

    private final BillingSettingsRepository settings;
    private final DocumentSeriesRepository series;
    private final BillingDocumentRepository documents;
    private final SdiProviderServiceImpl providers;
    private final ActivityLog activities;
    private final Clock clock;

    BillingSettingsServiceImpl(
            BillingSettingsRepository settings,
            DocumentSeriesRepository series,
            BillingDocumentRepository documents,
            SdiProviderServiceImpl providers,
            ActivityLog activities,
            Clock clock) {
        this.settings = settings;
        this.series = series;
        this.documents = documents;
        this.providers = providers;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public BillingSettingsResponse get() {
        return new BillingSettingsResponse(
                settings.findFirstByOrderByCreatedAtAsc()
                        .map(BillingSettingsServiceImpl::toDto)
                        .orElse(null),
                providers
                        .active()
                        .map(active -> active.provider().displayName())
                        .orElse(null));
    }

    @Override
    @Transactional
    public BillingSettingsResponse update(BillingSettingsDto request) {
        Seller seller = seller(request.seller());
        BillingSettings.Rules rules = new BillingSettings.Rules(
                request.receiptsEnabled(),
                request.autoSend(),
                request.stampDuty(),
                request.zeroRateNature(),
                Strings.trimToNull(request.zeroRateNote()),
                iban(request.iban()));
        settings.lock()
                .ifPresentOrElse(
                        current -> current.update(seller, rules), () -> create(new BillingSettings(seller, rules)));
        settings.flush();
        activities.record("BILLING_SETTINGS_CHANGED", "Dati di fatturazione modificati");
        return get();
    }

    private void create(BillingSettings created) {
        settings.save(created);
        if (series.count() == 0) {
            int year = today().getYear();
            series.save(new DocumentSeries("Fatture", DocumentType.INVOICE, "{n}/{yyyy}", year));
            series.save(new DocumentSeries("Note di credito", DocumentType.CREDIT_NOTE, "NC{n}/{yyyy}", year));
        }
    }

    @Override
    public List<SeriesResponse> series() {
        return series.findAllByOrderByTypeAscNameAsc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public SeriesResponse createSeries(SeriesRequest request) {
        requireFree(request, null);
        int year = today().getYear();
        DocumentSeries created = new DocumentSeries(request.name().trim(), request.type(), request.pattern(), year);
        apply(created, request, year);
        activities.record("BILLING_SETTINGS_CHANGED", "Sezionale " + request.name() + " creato");
        return toResponse(series.save(created));
    }

    @Override
    @Transactional
    public SeriesResponse updateSeries(UUID id, SeriesRequest request) {
        // Stesso blocco dell'emissione: nessuno prende un numero mentre il contatore cambia.
        settings.lock();
        DocumentSeries current = find(id);
        requireFree(request, id);
        if (current.getType() != request.type()) {
            throw invalidSeries("Il tipo di documento di un sezionale non si cambia: creane un altro");
        }
        if (current.getStorefrontId() == null && request.storefrontId() != null) {
            requireAnotherDefault(current);
        }
        int year = today().getYear();
        boolean restarted = request.nextNumber() != null && request.nextNumber() != current.peek(year);
        if (restarted && request.nextNumber() < current.peek(year) && documents.existsBySeriesId(id)) {
            throw invalidSeries("Il prossimo numero non puo' tornare indietro: ci sono gia' documenti emessi");
        }
        apply(current, request, year);
        activities.record("BILLING_SETTINGS_CHANGED", "Sezionale " + request.name() + " modificato");
        return toResponse(current);
    }

    @Override
    @Transactional
    public void deleteSeries(UUID id) {
        DocumentSeries current = find(id);
        if (documents.existsBySeriesId(id)) {
            throw invalidSeries("Il sezionale \"" + current.getName() + "\" ha gia' numerato dei documenti");
        }
        if (current.getStorefrontId() == null) {
            requireAnotherDefault(current);
        }
        series.delete(current);
        activities.record("BILLING_SETTINGS_CHANGED", "Sezionale " + current.getName() + " eliminato");
    }

    @Override
    public List<ExtensionResponse> providers() {
        return providers.list();
    }

    @Override
    @Transactional
    public ExtensionResponse updateProvider(String code, UpdateExtensionRequest request) {
        return providers.update(code, request);
    }

    private static void apply(DocumentSeries target, SeriesRequest request, int year) {
        target.update(request.name().trim(), request.storefrontId(), request.pattern(), request.yearlyReset());
        if (request.nextNumber() != null) {
            target.restartFrom(request.nextNumber(), year);
        }
    }

    private void requireFree(SeriesRequest request, @Nullable UUID own) {
        for (DocumentSeries other : series.findAll()) {
            if (other.getId().equals(own)) {
                continue;
            }
            if (other.getPattern().equalsIgnoreCase(request.pattern())) {
                throw invalidSeries(
                        "Il formato e' gia' usato da \"" + other.getName() + "\": i numeri si ripeterebbero");
            }
            if (other.getType() == request.type() && Objects.equals(other.getStorefrontId(), request.storefrontId())) {
                throw invalidSeries("C'e' gia' il sezionale \"" + other.getName() + "\" per questi documenti");
            }
        }
    }

    private void requireAnotherDefault(DocumentSeries current) {
        boolean other = series.findAll().stream()
                .anyMatch(candidate -> !candidate.getId().equals(current.getId())
                        && candidate.getType() == current.getType()
                        && candidate.getStorefrontId() == null);
        if (!other) {
            throw invalidSeries("Serve almeno un sezionale valido per tutte le insegne");
        }
    }

    private DocumentSeries find(UUID id) {
        return series.findById(id).orElseThrow(() -> new ResourceNotFoundException("Sezionale", id));
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), DocumentIssuerServiceImpl.ZONE);
    }

    private SeriesResponse toResponse(DocumentSeries item) {
        int year = today().getYear();
        long next = item.peek(year);
        return new SeriesResponse(
                item.getId(),
                item.getName(),
                item.getType(),
                item.getStorefrontId(),
                item.getPattern(),
                item.isYearlyReset(),
                next,
                item.format(next, year));
    }

    private static Seller seller(SellerDto dto) {
        String vatId = TaxIds.normalize(dto.vatId());
        if (!TaxIds.isVatId(vatId)) {
            throw new BusinessRuleException(
                    BillingErrorCode.INVALID_SETTINGS, "La partita IVA dell'azienda non e' valida");
        }
        String taxCode = Strings.trimToNull(dto.taxCode());
        if (taxCode != null && !TaxIds.isTaxCode(TaxIds.normalize(taxCode))) {
            throw new BusinessRuleException(
                    BillingErrorCode.INVALID_SETTINGS, "Il codice fiscale dell'azienda non e' valido");
        }
        return new Seller(
                new Seller.Identity(
                        dto.name().trim(), vatId, taxCode == null ? null : TaxIds.normalize(taxCode), dto.regime()),
                new Seller.Address(
                        dto.line().trim(), dto.postalCode(), dto.city().trim(), dto.province()),
                Strings.trimToNull(dto.reaOffice()),
                Strings.trimToNull(dto.reaNumber()));
    }

    private static BillingSettingsDto toDto(BillingSettings settings) {
        Seller seller = settings.getSeller();
        return new BillingSettingsDto(
                new SellerDto(
                        seller.getName(),
                        seller.getVatId(),
                        seller.getTaxCode(),
                        seller.getRegime(),
                        seller.getLine(),
                        seller.getPostalCode(),
                        seller.getCity(),
                        seller.getProvince(),
                        seller.getReaOffice(),
                        seller.getReaNumber()),
                settings.isReceiptsEnabled(),
                settings.isAutoSend(),
                settings.isStampDuty(),
                settings.getZeroRateNature(),
                settings.getZeroRateNote(),
                settings.getIban());
    }

    private static @Nullable String iban(@Nullable String given) {
        String iban = Strings.trimToNull(given);
        if (iban == null) {
            return null;
        }
        String clean = iban.replaceAll("\\s", "").toUpperCase(Locale.ROOT);
        if (!Ibans.isValid(clean)) {
            throw new BusinessRuleException(BillingErrorCode.INVALID_SETTINGS, "L'IBAN non e' valido");
        }
        return clean;
    }

    private static BusinessRuleException invalidSeries(String message) {
        return new BusinessRuleException(BillingErrorCode.INVALID_SERIES, message);
    }
}
