package it.orbita.helpdesk.service.impl;

import java.time.Clock;
import java.time.Duration;
import java.util.Locale;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.helpdesk.dao.SupportRequestRepository;
import it.orbita.helpdesk.dto.CustomerSupportResponse;
import it.orbita.helpdesk.dto.QuestionRequest;
import it.orbita.helpdesk.dto.QuestionResponse;
import it.orbita.helpdesk.dto.QuestionsInfoResponse;
import it.orbita.helpdesk.entity.SupportRequest;
import it.orbita.helpdesk.exception.HelpdeskErrorCode;
import it.orbita.helpdesk.model.SupportTopic;
import it.orbita.helpdesk.service.QuestionService;
import it.orbita.shared.exception.OrbitaException;
import it.orbita.shared.exception.ResourceNotFoundException;
import it.orbita.shared.security.AttemptLimiter;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.util.RandomCodes;

@Service
@Transactional(readOnly = true)
class QuestionServiceImpl implements QuestionService {

    private static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int MAX_REQUESTS_PER_EMAIL = 3;
    /** Piu' largo: dietro lo stesso indirizzo possono esserci molte persone. */
    private static final int MAX_REQUESTS_PER_IP = 20;

    private static final int MAX_MESSAGES = 10;
    private static final int MAX_SUBJECT = 80;

    private final SupportRequestRepository requests;
    private final CustomerAccountService accounts;
    private final SupportMailServiceImpl mail;
    private final AssistantServiceImpl assistant;
    private final AttemptLimiter attempts;
    private final Clock clock;

    QuestionServiceImpl(
            SupportRequestRepository requests,
            CustomerAccountService accounts,
            SupportMailServiceImpl mail,
            AssistantServiceImpl assistant,
            Clock clock) {
        this.requests = requests;
        this.accounts = accounts;
        this.mail = mail;
        this.assistant = assistant;
        this.attempts = new AttemptLimiter(WINDOW, clock);
        this.clock = clock;
    }

    @Override
    @Transactional
    public QuestionResponse open(@Nullable String session, QuestionRequest request, String clientIp) {
        CustomerIdentity account = accounts.find(session).orElse(null);
        String email = account == null ? request.email().strip().toLowerCase(Locale.ROOT) : account.email();
        String emailKey = "email:" + TenantContext.require() + ":" + email;
        String ipKey = "ip:" + clientIp;
        limit(emailKey, MAX_REQUESTS_PER_EMAIL);
        limit(ipKey, MAX_REQUESTS_PER_IP);
        attempts.record(emailKey);
        attempts.record(ipKey);
        String token = RandomCodes.secret();
        String message = request.message().strip();
        SupportRequest created = new SupportRequest(
                RandomCodes.readable("AS-", 8),
                customer(account, token, request, email),
                SupportTopic.OTHER,
                subject(message),
                message,
                clock.instant());
        SupportRequest saved = requests.saveAndFlush(created);
        mail.customerWrote(saved, message);
        mail.questionReceived(saved);
        assistant.answerLater(saved);
        return new QuestionResponse(token, CustomerSupportServiceImpl.toResponse(saved));
    }

    @Override
    public CustomerSupportResponse get(String token) {
        return CustomerSupportServiceImpl.toResponse(
                requests.findByLinkToken(token).orElseThrow(QuestionServiceImpl::unknownLink));
    }

    @Override
    @Transactional
    public CustomerSupportResponse write(String token, String message) {
        SupportRequest request = lock(token);
        String key = "message:" + request.getId();
        limit(key, MAX_MESSAGES);
        attempts.record(key);
        request.customerWrites(message, clock.instant());
        mail.customerWrote(request, message);
        assistant.answerLater(request);
        return CustomerSupportServiceImpl.toResponse(request);
    }

    @Override
    @Transactional
    public CustomerSupportResponse askForOperator(String token) {
        SupportRequest request = lock(token);
        if (!request.isOperatorRequested()) {
            request.askForOperator();
            mail.customerWrote(request, "Il cliente ha chiesto di parlare con una persona.");
        }
        return CustomerSupportServiceImpl.toResponse(request);
    }

    @Override
    public QuestionsInfoResponse info() {
        return new QuestionsInfoResponse(assistant.active());
    }

    private static SupportRequest.Customer customer(
            @Nullable CustomerIdentity account, String token, QuestionRequest request, String email) {
        String language = request.language() == null ? "it" : request.language();
        return account == null
                ? new SupportRequest.Customer(null, token, request.name().strip(), email, null, language)
                : new SupportRequest.Customer(
                        account.id(), token, account.fullName(), email, account.phone(), language);
    }

    /** In una chat non si chiede l'oggetto: lo staff vede l'inizio della domanda. */
    private static String subject(String message) {
        String line = message.replaceAll("\\s+", " ");
        return line.length() > MAX_SUBJECT ? line.substring(0, MAX_SUBJECT).strip() + "…" : line;
    }

    private SupportRequest lock(String token) {
        return requests.lockByLinkToken(token).orElseThrow(QuestionServiceImpl::unknownLink);
    }

    /** Il messaggio non ripete il segreto del link. */
    private static ResourceNotFoundException unknownLink() {
        return new ResourceNotFoundException("Richiesta", "del link");
    }

    private void limit(String key, int max) {
        Duration wait = attempts.waitFor(key, max);
        if (!wait.isZero()) {
            throw new OrbitaException(
                    HelpdeskErrorCode.TOO_MANY_MESSAGES,
                    "Hai scritto molti messaggi: riprova tra " + AttemptLimiter.describe(wait));
        }
    }
}
