package it.orbita.customer.service.impl;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.dao.CustomerRepository;
import it.orbita.customer.dto.CustomerContact;
import it.orbita.customer.dto.CustomerResponse;
import it.orbita.customer.dto.IdentifyCustomerRequest;
import it.orbita.customer.entity.Customer;
import it.orbita.customer.mapper.CustomerMapper;
import it.orbita.customer.service.CustomerService;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.CurrentUser;
import it.orbita.shared.util.PhoneNumbers;

/** Clienti finali: riconoscimento per telefono, consensi e contatti per l'agenda. */
@Service
@Transactional(readOnly = true)
class CustomerServiceImpl implements CustomerService {

    private static final String RESOURCE = "Cliente";

    private final CustomerRepository customers;
    private final CustomerMapper mapper;
    private final Clock clock;

    CustomerServiceImpl(CustomerRepository customers, CustomerMapper mapper, Clock clock) {
        this.customers = customers;
        this.mapper = mapper;
        this.clock = clock;
    }

    /**
     * Trova il cliente o lo crea. Non apre una transazione unica: se due richieste parallele creano
     * lo stesso cliente, il vincolo unico blocca la seconda, che rilegge la riga appena salvata.
     */
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public CustomerResponse identify(IdentifyCustomerRequest request) {
        String phone = PhoneNumbers.normalize(request.phone());
        String matchKey = Customer.matchKey(request.firstName(), request.lastName());
        // Chi prenota dal sito e' anonimo: puo' aggiungere l'email che manca, non cambiare quella gia' presente.
        boolean staff = CurrentUser.id().isPresent();
        Customer customer = customers
                .findByPhoneAndMatchKey(phone, matchKey)
                .map(known -> known.complete(request.email(), request.marketingConsent(), staff)
                        ? customers.saveAndFlush(known)
                        : known)
                .orElseGet(() -> create(request, phone, matchKey));
        return mapper.toResponse(customer);
    }

    @Override
    public CustomerResponse get(UUID id) {
        return mapper.toResponse(find(id));
    }

    @Override
    public CustomerContact getContact(UUID id) {
        return mapper.toContact(find(id));
    }

    @Override
    public List<CustomerContact> getContacts(Collection<UUID> ids) {
        return customers.findAllById(ids).stream().map(mapper::toContact).toList();
    }

    @Override
    public Set<UUID> idsByEmail(String email) {
        return customers.findByEmailIgnoreCase(email).stream()
                .map(Customer::getId)
                .collect(Collectors.toSet());
    }

    @Override
    @Transactional
    public void recordNoShow(UUID customerId, int blockThreshold) {
        find(customerId).recordNoShow(blockThreshold);
    }

    @Override
    @Transactional
    public CustomerResponse unblockOnlineBooking(UUID customerId) {
        Customer customer = find(customerId);
        customer.unblockOnlineBooking();
        return mapper.toResponse(customer);
    }

    private Customer create(IdentifyCustomerRequest request, String phone, String matchKey) {
        Customer customer = new Customer(
                request.firstName(),
                request.lastName(),
                phone,
                request.email(),
                request.marketingConsent(),
                clock.instant());
        try {
            return customers.saveAndFlush(customer);
        } catch (DataIntegrityViolationException concurrentInsert) {
            return customers.findByPhoneAndMatchKey(phone, matchKey).orElseThrow(() -> concurrentInsert);
        }
    }

    private Customer find(UUID id) {
        return customers.findById(id).orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }
}
