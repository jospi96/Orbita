package it.orbita.consulting.service.impl;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.consulting.dao.ClientCompanyRepository;
import it.orbita.consulting.dto.ClientContactDto;
import it.orbita.consulting.dto.ClientRequest;
import it.orbita.consulting.dto.ClientResponse;
import it.orbita.consulting.entity.ClientCompany;
import it.orbita.consulting.entity.ClientContact;
import it.orbita.consulting.exception.ConsultingErrorCode;
import it.orbita.consulting.service.ClientCompanyService;
import it.orbita.consulting.util.ServiceVats;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.PostalAddresses;
import it.orbita.shared.util.Strings;
import it.orbita.shared.util.TaxIds;

@Service
@Transactional(readOnly = true)
class ClientCompanyServiceImpl implements ClientCompanyService {

    private static final String ACTIVITY = "CONSULTING_CLIENT_CHANGED";
    private static final String ITALY = "IT";

    private final ClientCompanyRepository clients;
    private final ActivityLog activities;

    ClientCompanyServiceImpl(ClientCompanyRepository clients, ActivityLog activities) {
        this.clients = clients;
        this.activities = activities;
    }

    @Override
    public List<ClientResponse> list() {
        return clients.findAllWithContacts().stream()
                .map(ClientCompanyServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public ClientResponse create(ClientRequest request) {
        ClientCompany client = new ClientCompany();
        apply(client, request);
        ClientCompany saved = clients.save(client);
        activities.record(ACTIVITY, "Azienda cliente " + saved.getName() + " aggiunta");
        return toResponse(saved);
    }

    @Override
    @Transactional
    public ClientResponse update(UUID id, ClientRequest request) {
        ClientCompany client = require(id);
        apply(client, request);
        activities.record(ACTIVITY, "Azienda cliente " + client.getName() + " modificata");
        return toResponse(client);
    }

    ClientCompany require(UUID id) {
        return clients.findById(id).orElseThrow(() -> new ResourceNotFoundException("Azienda cliente", id));
    }

    private void apply(ClientCompany client, ClientRequest request) {
        ClientCompany.TaxDetails tax = tax(request);
        requireUnique(client, tax.vatId());
        client.describe(request.name(), request.notes(), request.active());
        client.invoiceTo(tax, address(request));
        client.payWithin(request.paymentDays(), request.endOfMonth());
        client.applyVat(request.vat() == null ? null : ServiceVats.checked(request.vat()));
        client.replaceContacts(request.contacts().stream()
                .map(c -> new ClientContact(c.name(), c.jobTitle(), c.email(), c.phone()))
                .toList());
    }

    private static ClientCompany.TaxDetails tax(ClientRequest request) {
        String vatId = normalized(request.vatId());
        String taxCode = normalized(request.taxCode());
        if (ITALY.equals(request.country())) {
            if (vatId != null && !TaxIds.isVatId(vatId)) {
                throw invalid("La partita IVA non e' valida");
            }
            if (taxCode != null && !TaxIds.isTaxCode(taxCode)) {
                throw invalid("Il codice fiscale non e' valido");
            }
        }
        String sdiCode = Strings.trimToNull(request.sdiCode());
        return new ClientCompany.TaxDetails(
                vatId,
                taxCode,
                sdiCode == null ? null : sdiCode.toUpperCase(Locale.ROOT),
                Strings.trimToNull(request.pec()));
    }

    private static ClientCompany.Address address(ClientRequest request) {
        String postalCode = Strings.trimToNull(request.postalCode());
        String province = Strings.trimToNull(request.province());
        if (postalCode != null && !PostalAddresses.isPostalCode(request.country(), postalCode)) {
            throw invalid("Il CAP non e' valido");
        }
        if (province != null && ITALY.equals(request.country())) {
            if (!PostalAddresses.isItalianProvince(province)) {
                throw invalid("La provincia va scritta con la sigla, per esempio MI");
            }
            province = province.toUpperCase(Locale.ROOT);
        }
        return new ClientCompany.Address(
                Strings.trimToNull(request.line()),
                postalCode,
                Strings.trimToNull(request.city()),
                province,
                request.country());
    }

    private static @Nullable String normalized(@Nullable String value) {
        String given = Strings.trimToNull(value);
        return given == null ? null : TaxIds.normalize(given);
    }

    private void requireUnique(ClientCompany client, @Nullable String vatId) {
        if (vatId == null) {
            return;
        }
        clients.findByVatId(vatId).stream()
                .filter(other -> !other.equals(client))
                .findFirst()
                .ifPresent(other -> {
                    throw new BusinessRuleException(
                            ConsultingErrorCode.DUPLICATE_CLIENT, "La partita IVA e' gia' di " + other.getName());
                });
    }

    private static BusinessRuleException invalid(String message) {
        return new BusinessRuleException(ConsultingErrorCode.INVALID_CLIENT, message);
    }

    private static ClientResponse toResponse(ClientCompany c) {
        return new ClientResponse(
                c.getId(),
                c.getName(),
                c.getVatId(),
                c.getTaxCode(),
                c.getSdiCode(),
                c.getPec(),
                c.getLine(),
                c.getPostalCode(),
                c.getCity(),
                c.getProvince(),
                c.getCountry(),
                c.getPaymentDays(),
                c.isEndOfMonth(),
                c.getVat() == null ? null : ServiceVats.toDto(c.getVat()),
                c.getNotes(),
                c.isActive(),
                c.getContacts().stream()
                        .map(x -> new ClientContactDto(x.getName(), x.getJobTitle(), x.getEmail(), x.getPhone()))
                        .toList());
    }
}
