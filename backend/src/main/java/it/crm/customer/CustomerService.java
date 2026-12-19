package it.crm.customer;

import java.util.NoSuchElementException;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final CustomerRepository customers;

    CustomerService(CustomerRepository customers) {
        this.customers = customers;
    }

    /** Ritrova il cliente per telefono + nome + cognome, o lo crea come ospite. */
    @Transactional
    public Customer findOrCreate(String firstName, String lastName, String phone, String email,
            boolean marketingConsent) {
        String normalized = PhoneNumbers.normalize(phone);
        return customers.findByPhoneAndFirstNameIgnoreCaseAndLastNameIgnoreCase(normalized, firstName.trim(),
                lastName.trim())
                .orElseGet(() -> customers.save(new Customer(firstName, lastName, phone, email, marketingConsent)));
    }

    @Transactional(readOnly = true)
    public Customer get(UUID id) {
        return customers.findById(id).orElseThrow(() -> new NoSuchElementException("Cliente non trovato: " + id));
    }

    @Transactional
    public void recordNoShow(UUID customerId, int blockThreshold) {
        get(customerId).recordNoShow(blockThreshold);
    }
}
