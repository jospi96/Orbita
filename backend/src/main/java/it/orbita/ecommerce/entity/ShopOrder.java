package it.orbita.ecommerce.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapKeyColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.ecommerce.model.OrderChannel;
import it.orbita.ecommerce.model.OrderGap;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.InvalidStateException;

/**
 * Ordine del negozio. Righe, importi, indirizzi e dati di fatturazione sono copiati al momento
 * dell'acquisto: cambiare il catalogo o le tariffe non tocca gli ordini gia' fatti. Gli importi sono
 * nella valuta dell'ordine, IVA inclusa; {@code totalEur} serve ai report.
 */
@Entity
@Table(name = "shop_order")
public class ShopOrder extends PlacedOrder {

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status;

    @Column(nullable = false, length = 3)
    private String currency;

    @Embedded
    private OrderCustomer customer;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "line", column = @Column(name = "ship_line")),
        @AttributeOverride(name = "postalCode", column = @Column(name = "ship_postal_code")),
        @AttributeOverride(name = "city", column = @Column(name = "ship_city")),
        @AttributeOverride(name = "province", column = @Column(name = "ship_province")),
        @AttributeOverride(name = "country", column = @Column(name = "ship_country"))
    })
    private @Nullable OrderAddress shippingAddress;

    /** Entro quando deve arrivare il pagamento (bonifico); dopo l'ordine si annulla da solo. */
    @Column(name = "payment_due_at")
    private @Nullable Instant paymentDueAt;

    @Column(name = "discount_code", length = 50)
    private @Nullable String discountCode;

    /** Identificativo del pagamento presso il provider (es. PaymentIntent di Stripe, ordine PayPal). */
    @Column(name = "payment_reference", length = 100)
    private @Nullable String paymentReference;

    @Column(name = "paid_at")
    private @Nullable Instant paidAt;

    @Column(name = "cancelled_at")
    private @Nullable Instant cancelledAt;

    @Embedded
    private OrderTotals totals;

    @Embedded
    private @Nullable InvoiceDetails invoice;

    @Column(name = "invoice_requested", nullable = false)
    private boolean invoiceRequested;

    @Column(name = "reservation_id")
    private @Nullable UUID reservationId;

    /** Da dove arriva la vendita: serve ai report. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderChannel channel = OrderChannel.SHOP;

    @Column(name = "quote_id")
    private @Nullable UUID quoteId;

    /** Presente solo negli ordini dei marketplace. */
    @Embedded
    private @Nullable MarketplaceOrigin marketplace;

    /** Dati che il marketplace non ha comunicato e che aspettano l'operatore. */
    @ElementCollection
    @CollectionTable(name = "shop_order_gap", joinColumns = @JoinColumn(name = "order_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "gap", nullable = false, length = 20)
    private Set<OrderGap> gaps = EnumSet.noneOf(OrderGap.class);

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "shop_order_line", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "position")
    private List<OrderLine> lines = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "shop_order_payment_info", joinColumns = @JoinColumn(name = "order_id"))
    @MapKeyColumn(name = "info_key", length = 50)
    @Column(name = "info_value", nullable = false, length = 500)
    private Map<String, String> paymentInfo = new LinkedHashMap<>();

    @Column(name = "custom_status_id")
    private @Nullable UUID customStatusId;

    /** Account del cliente; nullo per l'ospite. */
    @Column(name = "account_id")
    private @Nullable UUID accountId;

    @Column(name = "shipped_at")
    private @Nullable Instant shippedAt;

    @Column(name = "ready_at")
    private @Nullable Instant readyAt;

    @Column(name = "delivered_at")
    private @Nullable Instant deliveredAt;

    @Column(name = "refunded_total", nullable = false, precision = 12, scale = 2)
    private BigDecimal refundedTotal = BigDecimal.ZERO;

    @ElementCollection
    @CollectionTable(name = "shop_order_parcel", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "position")
    private List<OrderParcel> parcels = new ArrayList<>();

    @ElementCollection
    @CollectionTable(name = "shop_order_history", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "position")
    private List<OrderHistoryEntry> history = new ArrayList<>();

    /** Totale diviso per aliquota; vuoto per gli ordini nati prima delle regole IVA. */
    @ElementCollection
    @CollectionTable(name = "shop_order_vat", joinColumns = @JoinColumn(name = "order_id"))
    @OrderColumn(name = "position")
    private List<OrderVat> vat = new ArrayList<>();

    /** Quando si e' invitato il cliente a recensire: lo si fa una volta sola. */
    @Column(name = "review_requested_at")
    private @Nullable Instant reviewRequestedAt;

    protected ShopOrder() {}

    public ShopOrder(
            OrderHeader header,
            OrderCustomer customer,
            @Nullable String customerNote,
            OrderDelivery delivery,
            String paymentMethod,
            OrderTotals totals,
            @Nullable InvoiceDetails invoice,
            List<OrderLine> lines) {
        super(header, customerNote, delivery, paymentMethod);
        this.currency = header.currency();
        this.customer = Objects.requireNonNull(customer, "customer");
        this.shippingAddress = delivery.address();
        this.totals = Objects.requireNonNull(totals, "totals");
        this.invoice = invoice;
        this.invoiceRequested = invoice != null;
        this.lines.addAll(lines);
        this.status = OrderStatus.PENDING_PAYMENT;
    }

    // --- transizioni ---------------------------------------------------------------------------

    /** Collega la prenotazione della merce e fissa lo stato iniziale secondo il metodo di pagamento. */
    public void awaitPayment(@Nullable UUID reservationId, @Nullable Instant dueAt, Map<String, String> info) {
        this.reservationId = reservationId;
        this.paymentDueAt = dueAt;
        this.paymentInfo.clear();
        this.paymentInfo.putAll(info);
    }

    /** Pagamento alla consegna o al ritiro: l'ordine passa subito in preparazione. */
    public void confirmWithoutPayment(Map<String, String> info) {
        requireStatus(OrderStatus.PENDING_PAYMENT);
        this.paymentInfo.clear();
        this.paymentInfo.putAll(info);
        changeStatus(OrderStatus.PROCESSING);
    }

    /**
     * Incasso. Un ordine in attesa diventa pagato; con il pagamento alla consegna lo stato resta
     * quello che ha e si annota solo l'incasso.
     */
    public void markPaid(Instant now) {
        if (marketplace != null && !isBillable()) {
            throw new InvalidStateException(
                    EcommerceErrorCode.ORDER_STATE, "Completa prima i dati dell'ordine " + getNumber());
        }
        if (!isAwaitingCollection()) {
            throw new InvalidStateException(
                    EcommerceErrorCode.ORDER_STATE, "L'ordine " + getNumber() + " non e' in attesa di pagamento");
        }
        if (status == OrderStatus.PENDING_PAYMENT) {
            changeStatus(OrderStatus.PAID);
        }
        this.paidAt = now;
        this.paymentDueAt = null;
        record(now, "Pagamento ricevuto");
    }

    /** Vero se manca ancora l'incasso (bonifico in arrivo o pagamento alla consegna). */
    public boolean isAwaitingCollection() {
        return paidAt == null && status != OrderStatus.CANCELLED && status != OrderStatus.REFUNDED;
    }

    public void startProcessing(Instant now) {
        requireStatus("mettere in preparazione", OrderStatus.PAID);
        changeStatus(OrderStatus.PROCESSING);
        record(now, "In preparazione");
    }

    /** Aggiunge un collo spedito; il primo porta l'ordine in "spedito". */
    public void ship(OrderParcel parcel) {
        requireDelivery(DeliveryMethod.SHIPPING, "L'ordine " + getNumber() + " non va spedito");
        requireStatus("spedire", OrderStatus.PAID, OrderStatus.PROCESSING, OrderStatus.SHIPPED);
        parcels.add(parcel);
        if (status != OrderStatus.SHIPPED) {
            changeStatus(OrderStatus.SHIPPED);
            this.shippedAt = parcel.getShippedAt();
        }
        String carrier = parcel.getCarrier() == null ? "" : " con " + parcel.getCarrier();
        String tracking = parcel.getTrackingNumber() == null ? "" : " (" + parcel.getTrackingNumber() + ")";
        record(parcel.getShippedAt(), "Spedito" + carrier + tracking);
    }

    public void readyForPickup(Instant now) {
        requireDelivery(DeliveryMethod.PICKUP, "L'ordine " + getNumber() + " non ha il ritiro in sede");
        requireStatus("segnare pronto", OrderStatus.PAID, OrderStatus.PROCESSING);
        changeStatus(OrderStatus.READY_FOR_PICKUP);
        this.readyAt = now;
        record(now, "Pronto al ritiro");
    }

    /** Consegnato o ritirato. Un ordine di soli prodotti virtuali ci arriva senza spedizione. */
    public void deliver(Instant now) {
        if (getDeliveryMethod() == DeliveryMethod.NONE) {
            requireStatus("consegnare", OrderStatus.PAID, OrderStatus.PROCESSING);
        } else {
            requireStatus("consegnare", OrderStatus.SHIPPED, OrderStatus.READY_FOR_PICKUP);
        }
        changeStatus(OrderStatus.DELIVERED);
        this.deliveredAt = now;
        record(now, "Consegnato");
    }

    /** Applica (o toglie, con nullo) uno stato dell'azienda che precisa quello attuale. */
    public void applyCustomStatus(@Nullable CustomOrderStatus custom, Instant now) {
        if (custom != null && custom.getBaseStatus() != status) {
            throw new InvalidStateException(
                    EcommerceErrorCode.ORDER_STATE,
                    "Lo stato \"" + custom.getName() + "\" non vale per l'ordine " + getNumber()
                            + " in questo momento");
        }
        this.customStatusId = custom == null ? null : custom.getId();
        record(now, custom == null ? "Tolto lo stato personalizzato" : "Stato: " + custom.getName());
    }

    /** Registra un rimborso; quando si e' reso tutto l'ordine diventa rimborsato (se non e' annullato). */
    public void refund(BigDecimal amount, Instant now) {
        if (amount.signum() <= 0 || amount.compareTo(getRefundable()) > 0) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.REFUND_NOT_ALLOWED,
                    "Si possono ancora rimborsare al massimo " + getRefundable() + " " + currency);
        }
        this.refundedTotal = refundedTotal.add(amount);
        record(now, "Rimborsati " + amount + " " + currency);
        if (getRefundable().signum() == 0 && status != OrderStatus.CANCELLED) {
            changeStatus(OrderStatus.REFUNDED);
        }
    }

    /** Quanto resta da rimborsare: zero se l'ordine non e' stato incassato. */
    public BigDecimal getRefundable() {
        return paidAt == null ? BigDecimal.ZERO : totals.getTotal().subtract(refundedTotal);
    }

    public void addNote(String note, Instant now) {
        record(now, note);
    }

    /** Ordine nato dal link di un preventivo. */
    public void comeFrom(UUID quoteId, String quoteNumber, Instant now) {
        this.channel = OrderChannel.QUOTE;
        this.quoteId = quoteId;
        record(now, "Dal preventivo " + quoteNumber);
    }

    // --- marketplace ---------------------------------------------------------------------------

    /** Ordine fatto su un marketplace; {@code missing} e' quello che il canale non ha detto degli articoli. */
    public void comeFrom(MarketplaceOrigin origin, Set<OrderGap> missing, Instant now) {
        this.channel = OrderChannel.MARKETPLACE;
        this.marketplace = origin;
        this.gaps.addAll(missing);
        findPersonalGaps();
        record(now, "Da " + origin.getName() + ", ordine " + origin.getOrderId());
    }

    public @Nullable MarketplaceOrigin getMarketplace() {
        return marketplace;
    }

    public Set<OrderGap> getGaps() {
        return Set.copyOf(gaps);
    }

    /** Aggiorna cliente e destinazione. Dopo l'incasso il paese e' fermo: da li' dipende l'IVA. */
    public void completeCustomer(OrderCustomer newCustomer, @Nullable OrderAddress address) {
        this.customer = newCustomer;
        if (address != null) {
            if (paidAt != null
                    && shippingAddress != null
                    && !shippingAddress.getCountry().equals(address.getCountry())) {
                throw new InvalidStateException(
                        EcommerceErrorCode.ORDER_STATE,
                        "L'ordine " + getNumber() + " e' gia' stato incassato: il paese non si puo' piu' cambiare");
            }
            this.shippingAddress = address;
        }
        findPersonalGaps();
    }

    /** Righe e importi aggiornati, finche' l'ordine non e' incassato. */
    public void reprice(
            String newCurrency,
            List<OrderLine> newLines,
            OrderTotals newTotals,
            List<OrderVat> shares,
            Set<OrderGap> missing) {
        if (paidAt != null) {
            throw new InvalidStateException(
                    EcommerceErrorCode.ORDER_STATE,
                    "L'ordine " + getNumber() + " e' gia' stato incassato: gli importi non si possono piu' cambiare");
        }
        this.currency = newCurrency;
        this.lines.clear();
        this.lines.addAll(newLines);
        this.totals = newTotals;
        splitVat(shares);
        gaps.removeAll(Set.of(OrderGap.PRICES, OrderGap.PRODUCT));
        gaps.addAll(missing);
    }

    public void requestInvoice(InvoiceDetails details) {
        this.invoice = details;
        this.invoiceRequested = true;
    }

    public void stockMissing(boolean missing) {
        mark(OrderGap.STOCK, missing);
    }

    /** Vero se si conoscono importi, aliquote e paese: bastano per la fattura o il corrispettivo. */
    public boolean isBillable() {
        return shippingAddress != null && !gaps.contains(OrderGap.PRICES) && !gaps.contains(OrderGap.PRODUCT);
    }

    /** Vero se tocca all'operatore: prima del pagamento i dati possono ancora arrivare dal canale. */
    public boolean isToComplete() {
        return marketplace != null
                && marketplace.getPaidAt() != null
                && !gaps.isEmpty()
                && status != OrderStatus.CANCELLED
                && status != OrderStatus.REFUNDED;
    }

    private void findPersonalGaps() {
        mark(OrderGap.CUSTOMER, customer.isAnonymous());
        mark(OrderGap.ADDRESS, shippingAddress == null || !shippingAddress.isComplete());
    }

    private void mark(OrderGap gap, boolean missing) {
        if (missing) {
            gaps.add(gap);
        } else {
            gaps.remove(gap);
        }
    }

    public OrderChannel getChannel() {
        return channel;
    }

    public @Nullable UUID getQuoteId() {
        return quoteId;
    }

    public void assignTo(UUID accountId) {
        this.accountId = accountId;
    }

    private void changeStatus(OrderStatus next) {
        this.status = next;
        this.customStatusId = null;
    }

    private void record(Instant now, String description) {
        history.add(new OrderHistoryEntry(now, status, description));
    }

    /** Annulla un ordine non ancora consegnato al corriere o al cliente. */
    public void cancel(Instant now) {
        requireStatus(
                "annullare",
                OrderStatus.PENDING_PAYMENT,
                OrderStatus.PAID,
                OrderStatus.PROCESSING,
                OrderStatus.READY_FOR_PICKUP);
        changeStatus(OrderStatus.CANCELLED);
        this.cancelledAt = now;
        this.paymentDueAt = null;
        record(now, "Annullato");
    }

    /** Fissa la divisione del totale per aliquota, calcolata al checkout. */
    public void splitVat(List<OrderVat> shares) {
        this.vat.clear();
        this.vat.addAll(shares);
    }

    public List<OrderVat> getVat() {
        return List.copyOf(vat);
    }

    public void useDiscountCode(@Nullable String code) {
        this.discountCode = code;
    }

    public @Nullable String getDiscountCode() {
        return discountCode;
    }

    public void linkPaymentReference(@Nullable String reference) {
        this.paymentReference = reference;
    }

    public @Nullable String getPaymentReference() {
        return paymentReference;
    }

    public void linkReservation(@Nullable UUID reservationId) {
        this.reservationId = reservationId;
    }

    private void requireStatus(OrderStatus expected) {
        requireStatus("confermare", expected);
    }

    private void requireStatus(String action, OrderStatus... allowed) {
        if (!Set.of(allowed).contains(status)) {
            throw new InvalidStateException(
                    EcommerceErrorCode.ORDER_STATE,
                    "L'ordine " + getNumber() + " non si puo' " + action + " in questo stato");
        }
    }

    // --- lettura -------------------------------------------------------------------------------

    public OrderStatus getStatus() {
        return status;
    }

    public String getCurrency() {
        return currency;
    }

    public OrderCustomer getCustomer() {
        return customer;
    }

    public @Nullable OrderAddress getShippingAddress() {
        return shippingAddress;
    }

    public @Nullable Instant getPaymentDueAt() {
        return paymentDueAt;
    }

    public @Nullable Instant getPaidAt() {
        return paidAt;
    }

    public @Nullable Instant getCancelledAt() {
        return cancelledAt;
    }

    public @Nullable UUID getCustomStatusId() {
        return customStatusId;
    }

    public @Nullable UUID getAccountId() {
        return accountId;
    }

    public @Nullable Instant getShippedAt() {
        return shippedAt;
    }

    public @Nullable Instant getReadyAt() {
        return readyAt;
    }

    public @Nullable Instant getDeliveredAt() {
        return deliveredAt;
    }

    public @Nullable Instant getReviewRequestedAt() {
        return reviewRequestedAt;
    }

    public void reviewRequested(Instant now) {
        this.reviewRequestedAt = now;
    }

    /**
     * Vero quando il cliente ha gia' in mano la merce (o e' in viaggio): solo allora puo' recensirla.
     * I prodotti virtuali si recensiscono appena pagati.
     */
    public boolean isReviewable() {
        if (channel == OrderChannel.MARKETPLACE) {
            // Il cliente e' del marketplace: le recensioni si lasciano li'.
            return false;
        }
        return switch (status) {
            case SHIPPED, DELIVERED -> true;
            case PAID, PROCESSING -> getDeliveryMethod() == DeliveryMethod.NONE && paidAt != null;
            default -> false;
        };
    }

    public BigDecimal getRefundedTotal() {
        return refundedTotal;
    }

    public List<OrderParcel> getParcels() {
        return List.copyOf(parcels);
    }

    public List<OrderHistoryEntry> getHistory() {
        return List.copyOf(history);
    }

    public OrderTotals getTotals() {
        return totals;
    }

    public boolean isInvoiceRequested() {
        return invoiceRequested;
    }

    public @Nullable InvoiceDetails getInvoice() {
        return invoice;
    }

    public @Nullable UUID getReservationId() {
        return reservationId;
    }

    public List<OrderLine> getLines() {
        return List.copyOf(lines);
    }

    public Map<String, String> getPaymentInfo() {
        return Map.copyOf(paymentInfo);
    }

    public BigDecimal getTotal() {
        return totals.getTotal();
    }
}
