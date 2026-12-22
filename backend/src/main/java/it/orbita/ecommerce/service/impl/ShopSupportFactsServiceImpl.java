package it.orbita.ecommerce.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dto.OrderSettingsDto;
import it.orbita.ecommerce.dto.PickupPointResponse;
import it.orbita.ecommerce.dto.ShippingRateDto;
import it.orbita.ecommerce.dto.ShippingZoneResponse;
import it.orbita.ecommerce.service.OrderSettingsService;
import it.orbita.ecommerce.service.ShippingAdminService;
import it.orbita.ecommerce.service.StorefrontAdminService;
import it.orbita.helpdesk.service.SupportFactsService;

/** Spedizioni, ritiro, resi e annullo del negozio online. */
@Service
@Transactional(readOnly = true)
class ShopSupportFactsServiceImpl implements SupportFactsService {

    private static final int MAX_COUNTRIES = 40;

    private final StorefrontAdminService storefronts;
    private final ShippingAdminService shipping;
    private final OrderSettingsService settings;

    ShopSupportFactsServiceImpl(
            StorefrontAdminService storefronts, ShippingAdminService shipping, OrderSettingsService settings) {
        this.storefronts = storefronts;
        this.shipping = shipping;
        this.settings = settings;
    }

    @Override
    public List<String> facts() {
        if (storefronts.list().isEmpty()) {
            return List.of();
        }
        List<String> facts = new ArrayList<>();
        shipping.zones().stream()
                .filter(ShippingZoneResponse::active)
                .map(ShopSupportFactsServiceImpl::describe)
                .forEach(facts::add);
        shipping.pickupPoints().stream()
                .filter(PickupPointResponse::active)
                .map(point -> "Ritiro ordini del negozio online: %s, %s%s, costo %s euro"
                        .formatted(
                                point.name(),
                                point.address(),
                                point.openingHours() == null ? "" : ", " + point.openingHours(),
                                point.fee()))
                .forEach(facts::add);
        OrderSettingsDto rules = settings.get();
        facts.add(
                rules.returnsEnabled()
                        ? "Resi: entro %d giorni dalla consegna, dalla pagina dell'ordine. %s"
                                .formatted(
                                        rules.returnDays(),
                                        rules.returnInstructions() == null ? "" : rules.returnInstructions())
                        : "Il reso non si chiede online");
        Integer cancel = rules.customerCancelMinutes();
        if (cancel != null && cancel > 0) {
            facts.add("Un ordine non ancora spedito si annulla dalla sua pagina entro %d minuti dall'acquisto"
                    .formatted(cancel));
        }
        return facts;
    }

    private static String describe(ShippingZoneResponse zone) {
        String countries = zone.allOtherCountries()
                ? "tutti gli altri paesi"
                : zone.countries().stream()
                        .limit(MAX_COUNTRIES)
                        .map(code -> Locale.of("", code).getDisplayCountry(Locale.ITALIAN))
                        .collect(Collectors.joining(", "));
        String rates = zone.rates().stream()
                .filter(ShippingRateDto::active)
                .map(ShopSupportFactsServiceImpl::describe)
                .collect(Collectors.joining("; "));
        return "Spedizione in %s (%s): %s".formatted(zone.name(), countries, rates);
    }

    private static String describe(ShippingRateDto rate) {
        String unit = switch (rate.basis()) {
            case FLAT -> "";
            case WEIGHT -> " grammi";
            case AMOUNT -> " euro di prodotti";
        };
        StringBuilder text =
                new StringBuilder(rate.name()).append(' ').append(rate.price()).append(" euro");
        if (!unit.isEmpty() && rate.minValue() != null) {
            text.append(", da ").append(rate.minValue()).append(unit);
        }
        if (!unit.isEmpty() && rate.maxValue() != null) {
            text.append(", sotto ").append(rate.maxValue()).append(unit);
        }
        if (rate.freeAbove() != null) {
            text.append(", gratis da ").append(rate.freeAbove()).append(" euro");
        }
        return text.toString();
    }
}
