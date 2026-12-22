package it.orbita.ecommerce.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.QuotePaymentMode;
import it.orbita.ecommerce.model.QuoteStatus;
import it.orbita.shared.entity.TenantScopedEntity;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.InvalidStateException;

/**
 * Preventivo che l'azienda manda al cliente con un link per comprarlo. Ogni modifica lo riporta in
 * bozza e cambia {@code revision}: cosi' il cliente compra sempre la versione che ha davanti.
 */
@Entity
@Table(name = "shop_quote")
public class Quote extends TenantScopedEntity {

    @Column(nullable = false, length = 20, updatable = false)
    private String number;

    /** Segreto del link di acquisto. */
    @Column(nullable = false, length = 64, unique = true, updatable = false)
    private String token;

    @Column(name = "storefront_id", nullable = false)
    private UUID storefrontId;

    @Column(nullable = false, length = 2)
    private String language;

    @Column(nullable = false, length = 3)
    private String currency;

    @Embedded
    private OrderCustomer customer;

    /** Ultimo giorno in cui il cliente puo' comprare. */
    @Column(name = "valid_until", nullable = false)
    private LocalDate validUntil;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_mode", nullable = false, length = 20)
    private QuotePaymentMode paymentMode;

    @Column(name = "customer_message", length = 2000)
    private @Nullable String customerMessage;

    @Column(name = "internal_note", length = 2000)
    private @Nullable String internalNote;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuoteStatus status = QuoteStatus.DRAFT;

    @Column(nullable = false)
    private int revision;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private Instant issuedAt;

    @Column(name = "sent_at")
    private @Nullable Instant sentAt;

    @Column(name = "accepted_at")
    private @Nullable Instant acceptedAt;

    @Column(name = "extension_asked_at")
    private @Nullable Instant extensionAskedAt;

    @Column(name = "extension_note", length = 1000)
    private @Nullable String extensionNote;

    @Column(name = "order_id")
    private @Nullable UUID orderId;

    @Column(name = "order_number", length = 20)
    private @Nullable String orderNumber;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "shop_quote_line", joinColumns = @JoinColumn(name = "quote_id"))
    @OrderColumn(name = "position")
    private List<QuoteLine> lines = new ArrayList<>();

    protected Quote() {}

    public Quote(String number, String token, Content content, Instant now) {
        this.number = number;
        this.token = token;
        this.issuedAt = now;
        apply(content);
    }

    /** Tutto quello che l'operatore puo' cambiare. */
    public record Content(
            UUID storefrontId,
            String language,
            String currency,
            OrderCustomer customer,
            LocalDate validUntil,
            QuotePaymentMode paymentMode,
            @Nullable String customerMessage,
            @Nullable String internalNote,
            List<QuoteLine> lines) {}

    /** Modifica il preventivo: va rimandato perche' il cliente lo possa comprare. */
    public void update(Content content) {
        requireOpen();
        apply(content);
        this.status = QuoteStatus.DRAFT;
        this.acceptedAt = null;
    }

    private void apply(Content content) {
        this.storefrontId = content.storefrontId();
        this.language = content.language();
        this.currency = content.currency();
        this.customer = content.customer();
        this.validUntil = content.validUntil();
        this.paymentMode = content.paymentMode();
        this.customerMessage = content.customerMessage();
        this.internalNote = content.internalNote();
        this.lines.clear();
        this.lines.addAll(content.lines());
        this.revision++;
    }

    /** Manda (o rimanda) il preventivo; chiude l'eventuale richiesta di proroga. */
    public void send(LocalDate today, Instant now) {
        requireOpen();
        if (validUntil.isBefore(today)) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_QUOTE, "La data di validita' e' passata: spostala prima di mandarlo");
        }
        if (status == QuoteStatus.DRAFT) {
            this.status = QuoteStatus.SENT;
        }
        this.sentAt = now;
        this.extensionAskedAt = null;
        this.extensionNote = null;
    }

    public void cancel() {
        requireOpen();
        this.status = QuoteStatus.CANCELLED;
    }

    /** Un preventivo accettato non scade piu': resta da pagare. */
    public boolean isExpired(LocalDate today) {
        return status == QuoteStatus.SENT && validUntil.isBefore(today);
    }

    public void accept(LocalDate today, Instant now) {
        requireAvailable(today);
        if (paymentMode != QuotePaymentMode.ACCEPT_FIRST) {
            throw new InvalidStateException(EcommerceErrorCode.QUOTE_STATE, "Questo preventivo si conferma pagandolo");
        }
        if (status == QuoteStatus.SENT) {
            this.status = QuoteStatus.ACCEPTED;
            this.acceptedAt = now;
        }
    }

    public void askExtension(@Nullable String note, Instant now) {
        if (status != QuoteStatus.SENT) {
            throw new InvalidStateException(
                    EcommerceErrorCode.QUOTE_STATE, "Per questo preventivo non serve una proroga");
        }
        this.extensionAskedAt = now;
        this.extensionNote = note;
    }

    /** Controlla che il cliente possa comprare adesso. */
    public void requirePurchasable(LocalDate today) {
        requireAvailable(today);
        if (paymentMode == QuotePaymentMode.ACCEPT_FIRST && status != QuoteStatus.ACCEPTED) {
            throw new InvalidStateException(EcommerceErrorCode.QUOTE_STATE, "Prima di pagare accetta il preventivo");
        }
    }

    private void requireAvailable(LocalDate today) {
        if (status != QuoteStatus.SENT && status != QuoteStatus.ACCEPTED) {
            throw new InvalidStateException(
                    EcommerceErrorCode.QUOTE_STATE, "Il preventivo " + number + " non e' disponibile");
        }
        if (isExpired(today)) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.QUOTE_EXPIRED, "Il preventivo e' scaduto: puoi chiedere una proroga");
        }
    }

    public void ordered(UUID orderId, String orderNumber) {
        this.status = QuoteStatus.ORDERED;
        this.orderId = orderId;
        this.orderNumber = orderNumber;
    }

    /** L'ordine e' stato annullato senza essere pagato: il cliente puo' ricomprare dal link. */
    public void reopen(UUID cancelledOrder) {
        if (status == QuoteStatus.ORDERED && cancelledOrder.equals(orderId)) {
            this.status = acceptedAt == null ? QuoteStatus.SENT : QuoteStatus.ACCEPTED;
            this.orderId = null;
            this.orderNumber = null;
        }
    }

    private void requireOpen() {
        if (status == QuoteStatus.ORDERED || status == QuoteStatus.CANCELLED) {
            throw new InvalidStateException(
                    EcommerceErrorCode.QUOTE_STATE, "Il preventivo " + number + " e' chiuso e non si modifica piu'");
        }
    }

    // --- lettura -------------------------------------------------------------------------------

    public boolean needsDelivery() {
        return lines.stream().anyMatch(QuoteLine::isPhysical);
    }

    public BigDecimal getSubtotal() {
        return lines.stream().map(QuoteLine::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal getShipping() {
        return lines.stream().map(QuoteLine::getShipping).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public String getNumber() {
        return number;
    }

    public String getToken() {
        return token;
    }

    public UUID getStorefrontId() {
        return storefrontId;
    }

    public String getLanguage() {
        return language;
    }

    public String getCurrency() {
        return currency;
    }

    public OrderCustomer getCustomer() {
        return customer;
    }

    public LocalDate getValidUntil() {
        return validUntil;
    }

    public QuotePaymentMode getPaymentMode() {
        return paymentMode;
    }

    public @Nullable String getCustomerMessage() {
        return customerMessage;
    }

    public @Nullable String getInternalNote() {
        return internalNote;
    }

    public QuoteStatus getStatus() {
        return status;
    }

    public int getRevision() {
        return revision;
    }

    public Instant getIssuedAt() {
        return issuedAt;
    }

    public @Nullable Instant getSentAt() {
        return sentAt;
    }

    public @Nullable Instant getAcceptedAt() {
        return acceptedAt;
    }

    public @Nullable Instant getExtensionAskedAt() {
        return extensionAskedAt;
    }

    public @Nullable String getExtensionNote() {
        return extensionNote;
    }

    public @Nullable UUID getOrderId() {
        return orderId;
    }

    public @Nullable String getOrderNumber() {
        return orderNumber;
    }

    public List<QuoteLine> getLines() {
        return List.copyOf(lines);
    }
}
