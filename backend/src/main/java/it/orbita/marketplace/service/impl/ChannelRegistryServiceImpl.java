package it.orbita.marketplace.service.impl;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.extension.service.ExtensionService;
import it.orbita.marketplace.channel.ListingChannel;
import it.orbita.marketplace.channel.MarketplaceChannel;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.tenant.model.ModuleCode;
import it.orbita.tenant.service.TenantService;

/** Canali disponibili nella piattaforma e loro credenziali per l'azienda corrente. */
@Service
@Transactional(readOnly = true)
class ChannelRegistryServiceImpl {

    private final Map<String, MarketplaceChannel> channels;
    private final ExtensionService extensions;
    private final TenantService tenants;

    ChannelRegistryServiceImpl(List<MarketplaceChannel> channels, ExtensionService extensions, TenantService tenants) {
        this.channels = channels.stream()
                .sorted(Comparator.comparing(MarketplaceChannel::displayName))
                .collect(Collectors.toMap(
                        MarketplaceChannel::code, Function.identity(), (a, b) -> a, LinkedHashMap::new));
        this.extensions = extensions;
        this.tenants = tenants;
    }

    Collection<MarketplaceChannel> all() {
        return channels.values();
    }

    MarketplaceChannel get(String code) {
        MarketplaceChannel channel = channels.get(code);
        if (channel == null) {
            throw new ResourceNotFoundException("Canale", code);
        }
        return channel;
    }

    /** Codici dei canali su cui si scrive. */
    Set<String> listingCodes() {
        return channels.values().stream()
                .filter(ListingChannel.class::isInstance)
                .map(MarketplaceChannel::code)
                .collect(Collectors.toSet());
    }

    /** Parametri del canale, vuoti se l'azienda non lo ha attivato o non ha piu' l'e-commerce. */
    Optional<Map<String, String>> configuration(String code) {
        boolean shop = tenants.get(TenantContext.require()).modules().contains(ModuleCode.ECOMMERCE);
        return shop ? extensions.configuration(code) : Optional.empty();
    }
}
