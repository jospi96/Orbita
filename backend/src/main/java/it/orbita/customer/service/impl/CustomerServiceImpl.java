package it.orbita.customer.service.impl;

import java.time.Clock;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.dao.CustomerRepository;
import it.orbita.customer.dto.CustomerContact;
import it.orbita.customer.dto.CustomerResponse;
import it.orbita.customer.dto.IdentifyCustomerRequest;
import it.orbita.customer.entity.Customer;
import it.orbita.customer.mapper.CustomerMapper;
import it.orbita.customer.service.CustomerService;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.util.PhoneNumbers;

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

    @Override
    @Transactional
    public CustomerResponse identify(IdentifyCustomerRequest request) {
        String phone = PhoneNumbers.normalize(request.phone());
        Customer customer = customers
                .findByPhoneAndFirstNameIgnoreCaseAndLastNameIgnoreCase(
                        phone, request.firstName().strip(), request.lastName().strip())
                .orElseGet(() -> customers.save(new Customer(
                        request.firstName(),
                        request.lastName(),
                        phone,
                        request.email(),
                        request.marketingConsent(),
                        clock.instant())));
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
    @Transactional
    public void recordNoShow(UUID customerId, int blockThreshold) {
        find(customerId).recordNoShow(blockThreshold);
    }

    private Customer find(UUID id) {
        return customers.findById(id).orElseThrow(() -> new ResourceNotFoundException(RESOURCE, id));
    }
}
