package it.orbita.billing.service.impl;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import it.orbita.billing.spi.EInvoiceProvider;
import it.orbita.extension.service.ExtensionService;

/** Trova l'intermediario attivato dall'azienda corrente. */
@Service
class SdiProviderServiceImpl {

    private final List<EInvoiceProvider> providers;
    private final ExtensionService extensions;

    SdiProviderServiceImpl(List<EInvoiceProvider> providers, ExtensionService extensions) {
        this.providers = providers.stream()
                .sorted(Comparator.comparing(EInvoiceProvider::code))
                .toList();
        this.extensions = extensions;
    }

    record ActiveProvider(EInvoiceProvider provider, Map<String, String> configuration) {}

    /** L'intermediario attivo; se sono piu' di uno vale il primo in ordine di codice. */
    Optional<ActiveProvider> active() {
        return providers.stream()
                .flatMap(provider -> extensions
                        .configuration(provider.code())
                        .map(configuration -> new ActiveProvider(provider, configuration))
                        .stream())
                .findFirst();
    }
}
