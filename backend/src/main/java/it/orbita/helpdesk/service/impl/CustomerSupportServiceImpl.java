package it.orbita.helpdesk.service.impl;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.helpdesk.dao.SupportRequestRepository;
import it.orbita.helpdesk.dto.CustomerSupportResponse;
import it.orbita.helpdesk.dto.OpenSupportRequest;
import it.orbita.helpdesk.dto.SupportReference;
import it.orbita.helpdesk.entity.SupportRequest;
import it.orbita.helpdesk.exception.HelpdeskErrorCode;
import it.orbita.helpdesk.model.SupportTopic;
import it.orbita.helpdesk.service.CustomerSupportService;
import it.orbita.helpdesk.service.SupportReferenceService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.AttemptLimiter;

@Service
@Transactional(readOnly = true)
class CustomerSupportServiceImpl implements CustomerSupportService {

    private static final int MAX_REQUESTS = 50;
    private static final int MAX_MESSAGES_PER_WINDOW = 10;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    /** Senza caratteri che si confondono al telefono (0/O, 1/I). */
    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    private static final int CODE_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SupportRequestRepository requests;
    private final CustomerAccountService accounts;
    private final Map<SupportTopic, SupportReferenceService> references;
    private final AttemptLimiter messages;
    private final Clock clock;

    CustomerSupportServiceImpl(
            SupportRequestRepository requests,
            CustomerAccountService accounts,
            List<SupportReferenceService> references,
            Clock clock) {
        this.requests = requests;
        this.accounts = accounts;
        this.references =
                references.stream().collect(Collectors.toMap(SupportReferenceService::topic, Function.identity()));
        this.messages = new AttemptLimiter(WINDOW, clock);
        this.clock = clock;
    }

    @Override
    public List<CustomerSupportResponse> mine(@Nullable String session) {
        CustomerIdentity customer = accounts.require(session);
        return requests.findByAccountIdOrderByLastMessageAtDesc(customer.id(), Limit.of(MAX_REQUESTS)).stream()
                .map(CustomerSupportServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public CustomerSupportResponse open(@Nullable String session, OpenSupportRequest request) {
        CustomerIdentity customer = accounts.require(session);
        limit(customer);
        SupportRequest created = new SupportRequest(
                newNumber(),
                new SupportRequest.Customer(
                        customer.id(),
                        customer.fullName(),
                        customer.email(),
                        customer.phone(),
                        request.language() == null ? "it" : request.language()),
                request.topic(),
                request.subject(),
                request.message(),
                clock.instant());
        if (request.topic() != SupportTopic.OTHER) {
            SupportReference reference = reference(customer, request);
            created.about(reference.id(), reference.label());
        }
        return toResponse(requests.save(created));
    }

    @Override
    @Transactional
    public CustomerSupportResponse write(@Nullable String session, UUID requestId, String message) {
        CustomerIdentity customer = accounts.require(session);
        SupportRequest request = own(customer, requestId);
        limit(customer);
        request.customerWrites(message, clock.instant());
        return toResponse(request);
    }

    @Override
    @Transactional
    public CustomerSupportResponse close(@Nullable String session, UUID requestId) {
        SupportRequest request = own(accounts.require(session), requestId);
        request.close(clock.instant());
        return toResponse(request);
    }

    private SupportReference reference(CustomerIdentity customer, OpenSupportRequest request) {
        SupportReferenceService service = references.get(request.topic());
        if (service == null || request.reference() == null) {
            throw unknownReference();
        }
        return service.find(customer, request.reference()).orElseThrow(CustomerSupportServiceImpl::unknownReference);
    }

    private static BusinessRuleException unknownReference() {
        return new BusinessRuleException(
                HelpdeskErrorCode.INVALID_REFERENCE, "Scegli uno dei tuoi ordini o appuntamenti");
    }

    private SupportRequest own(CustomerIdentity customer, UUID requestId) {
        return requests.lockById(requestId)
                .filter(request -> request.getAccountId().equals(customer.id()))
                .orElseThrow(() -> new ResourceNotFoundException("Richiesta", requestId));
    }

    private void limit(CustomerIdentity customer) {
        String key = customer.id().toString();
        Duration wait = messages.waitFor(key, MAX_MESSAGES_PER_WINDOW);
        if (!wait.isZero()) {
            throw new OrbitaException(
                    HelpdeskErrorCode.TOO_MANY_MESSAGES,
                    "Hai scritto molti messaggi: riprova tra " + AttemptLimiter.describe(wait));
        }
        messages.record(key);
    }

    /** Codice casuale: non serve un contatore per azienda e non dice quante richieste riceve. */
    private static String newNumber() {
        StringBuilder code = new StringBuilder("AS-");
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    private static CustomerSupportResponse toResponse(SupportRequest request) {
        return new CustomerSupportResponse(
                request.getId(),
                request.getNumber(),
                request.getTopic(),
                request.getReferenceLabel(),
                request.getSubject(),
                request.getStatus(),
                request.getOpenedAt(),
                request.getLastMessageAt(),
                SupportServiceImpl.messages(request));
    }
}
