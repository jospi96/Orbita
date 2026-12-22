package it.orbita.helpdesk.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.helpdesk.exception.HelpdeskErrorCode;
import it.orbita.helpdesk.model.SupportStatus;
import it.orbita.helpdesk.model.SupportTopic;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.InvalidStateException;
import it.orbita.shared.util.Strings;

/**
 * Richiesta di assistenza di un cliente, con i messaggi scambiati. Nome e recapiti sono quelli
 * dell'account quando e' stata aperta.
 */
@Entity
@Table(name = "support_request")
public class SupportRequest extends TenantScopedEntity {

    /** Oltre si apre un'altra richiesta: la conversazione si legge tutta insieme. */
    static final int MAX_MESSAGES = 200;

    @Column(nullable = false, length = 20, updatable = false)
    private String number;

    /** Nullo per chi ha scritto senza account. */
    @Column(name = "account_id", updatable = false)
    private @Nullable UUID accountId;

    /** Segreto del link con cui si segue una domanda della home; nullo se si e' scritto dall'account. */
    @Column(name = "link_token", length = 50, updatable = false)
    private @Nullable String linkToken;

    @Column(name = "customer_name", nullable = false, length = 201)
    private String customerName;

    @Column(name = "customer_email", nullable = false, length = 200)
    private String customerEmail;

    @Column(name = "customer_phone", length = 50)
    private @Nullable String customerPhone;

    @Column(nullable = false, length = 5)
    private String language;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SupportTopic topic;

    @Column(name = "reference_id")
    private @Nullable UUID referenceId;

    @Column(name = "reference_label", length = 200)
    private @Nullable String referenceLabel;

    @Column(nullable = false, length = 200)
    private String subject;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SupportStatus status = SupportStatus.OPEN;

    /** Il cliente vuole una persona: l'assistente automatico non risponde piu'. */
    @Column(name = "operator_requested", nullable = false)
    private boolean operatorRequested;

    @Column(name = "opened_at", nullable = false, updatable = false)
    private Instant openedAt;

    @Column(name = "last_message_at", nullable = false)
    private Instant lastMessageAt;

    @Column(name = "closed_at")
    private @Nullable Instant closedAt;

    @ElementCollection
    @CollectionTable(name = "support_message", joinColumns = @JoinColumn(name = "request_id"))
    @OrderColumn(name = "position")
    private List<SupportMessage> messages = new ArrayList<>();

    protected SupportRequest() {}

    /** Cliente che apre la richiesta: con un account, o con il segreto del link per le domande della home. */
    public record Customer(
            @Nullable UUID accountId,
            @Nullable String linkToken,
            String name,
            String email,
            @Nullable String phone,
            String language) {}

    public SupportRequest(
            String number, Customer customer, SupportTopic topic, String subject, String message, Instant now) {
        this.number = number;
        this.accountId = customer.accountId();
        this.linkToken = customer.linkToken();
        this.customerName = customer.name();
        this.customerEmail = customer.email();
        this.customerPhone = customer.phone();
        this.language = customer.language();
        this.topic = topic;
        this.subject = Strings.requireText(subject, "Oggetto");
        this.openedAt = now;
        add(new SupportMessage(false, customerName, message, now));
    }

    public void about(UUID id, String label) {
        this.referenceId = id;
        this.referenceLabel = label;
    }

    /** Il cliente scrive ancora: la richiesta torna da gestire. */
    public void customerWrites(String message, Instant now) {
        requireNotClosed();
        add(new SupportMessage(false, customerName, message, now));
        this.status = SupportStatus.OPEN;
    }

    public void staffAnswers(String author, String message, Instant now) {
        requireNotClosed();
        add(new SupportMessage(true, author, message, now));
        this.status = SupportStatus.ANSWERED;
    }

    /** Risposta dell'assistente automatico: la richiesta non aspetta piu' lo staff. */
    public void assistantAnswers(String author, String message, Instant now) {
        requireNotClosed();
        add(SupportMessage.automatic(author, message, now));
        this.status = SupportStatus.ANSWERED;
    }

    /**
     * L'assistente risponde solo nella chat, se tocca allo staff, e finche' non entra una persona. Oltre il
     * massimo di risposte e' meglio che ci pensi lo staff.
     */
    public boolean assistantMayAnswer(int maxAnswers) {
        return linkToken != null
                && status == SupportStatus.OPEN
                && !operatorRequested
                && messages.stream().noneMatch(message -> message.isFromStaff() && !message.isAutomatic())
                && messages.stream().filter(SupportMessage::isAutomatic).count() < maxAnswers;
    }

    /** Il cliente chiede una persona: la richiesta torna allo staff. */
    public void askForOperator() {
        requireNotClosed();
        this.operatorRequested = true;
        this.status = SupportStatus.OPEN;
    }

    public void close(Instant now) {
        requireNotClosed();
        this.status = SupportStatus.CLOSED;
        this.closedAt = now;
    }

    public void reopen() {
        if (status != SupportStatus.CLOSED) {
            throw new InvalidStateException(
                    HelpdeskErrorCode.REQUEST_CLOSED, "La richiesta " + number + " e' gia' aperta");
        }
        this.status = SupportStatus.OPEN;
        this.closedAt = null;
    }

    private void add(SupportMessage message) {
        if (messages.size() >= MAX_MESSAGES) {
            throw new InvalidStateException(
                    HelpdeskErrorCode.CONVERSATION_FULL,
                    "La richiesta " + number + " ha troppi messaggi: aprine un'altra");
        }
        messages.add(message);
        this.lastMessageAt = message.getSentAt();
    }

    private void requireNotClosed() {
        if (status == SupportStatus.CLOSED) {
            throw new InvalidStateException(HelpdeskErrorCode.REQUEST_CLOSED, "La richiesta " + number + " e' chiusa");
        }
    }

    public String getNumber() {
        return number;
    }

    /** Vero se la richiesta e' dell'account, o di un ospite con la stessa email verificata. */
    public boolean belongsTo(UUID account, @Nullable String verifiedEmail) {
        return accountId == null ? customerEmail.equals(verifiedEmail) : accountId.equals(account);
    }

    public @Nullable String getLinkToken() {
        return linkToken;
    }

    /** Aperta senza account: nessuno ha controllato che l'email sia di chi scrive. */
    public boolean isGuest() {
        return accountId == null;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public @Nullable String getCustomerPhone() {
        return customerPhone;
    }

    public String getLanguage() {
        return language;
    }

    public SupportTopic getTopic() {
        return topic;
    }

    public @Nullable UUID getReferenceId() {
        return referenceId;
    }

    public @Nullable String getReferenceLabel() {
        return referenceLabel;
    }

    public String getSubject() {
        return subject;
    }

    public SupportStatus getStatus() {
        return status;
    }

    public boolean isOperatorRequested() {
        return operatorRequested;
    }

    public Instant getOpenedAt() {
        return openedAt;
    }

    public Instant getLastMessageAt() {
        return lastMessageAt;
    }

    public @Nullable Instant getClosedAt() {
        return closedAt;
    }

    public List<SupportMessage> getMessages() {
        return List.copyOf(messages);
    }
}
