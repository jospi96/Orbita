package it.orbita.agenda.service.impl;

import java.util.List;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.agenda.dto.ServiceResponse;
import it.orbita.agenda.service.CatalogService;
import it.orbita.helpdesk.service.SupportFactsService;

/** Servizi del salone con prezzo e durata, come nella pagina di prenotazione. */
@Service
@Transactional(readOnly = true)
class AgendaSupportFactsServiceImpl implements SupportFactsService {

    private final CatalogService catalog;

    AgendaSupportFactsServiceImpl(CatalogService catalog) {
        this.catalog = catalog;
    }

    @Override
    public List<String> facts() {
        List<ServiceResponse> services = catalog.listServices().stream()
                .filter(ServiceResponse::bookableOnline)
                .toList();
        if (services.isEmpty()) {
            return List.of();
        }
        return Stream.concat(
                        Stream.of("Gli appuntamenti si prenotano online dalla pagina Prenota; dall'Area cliente si"
                                + " vedono e si disdicono"),
                        services.stream()
                                .map(service -> "Servizio %s: %s euro, %d minuti"
                                        .formatted(service.name(), service.price(), service.durationMinutes())))
                .toList();
    }
}
