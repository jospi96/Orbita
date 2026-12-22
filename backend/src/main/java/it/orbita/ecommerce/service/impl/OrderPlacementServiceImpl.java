package it.orbita.ecommerce.service.impl;

import java.net.URI;
import java.net.URISyntaxException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import it.orbita.ecommerce.dto.AddressDto;
import it.orbita.ecommerce.dto.InvoiceRequest;
import it.orbita.ecommerce.dto.PlaceOrderRequest;
import it.orbita.ecommerce.entity.InvoiceDetails;
import it.orbita.ecommerce.entity.OrderAddress;
import it.orbita.ecommerce.entity.OrderCustomer;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.event.OrderPlaced;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.model.DeliveryMethod;
import it.orbita.ecommerce.payment.PaymentContext;
import it.orbita.ecommerce.payment.PaymentMethod;
import it.orbita.ecommerce.payment.PaymentStart;
import it.orbita.inventory.service.ReservationService;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.tenancy.TenantContext;
import it.orbita.shared.util.PostalAddresses;
import it.orbita.shared.util.Strings;
import it.orbita.shared.util.TaxIds;

/**
 * Passi comuni alla nascita di un ordine, dal carrello o da un preventivo: dati del cliente, numero e
 * link segreto, avvio del pagamento e annuncio.
 */
@Service
class OrderPlacementServiceImpl {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String TOKEN_PLACEHOLDER = "{token}";

    private final CheckoutPricingServiceImpl pricing;
    private final ReservationService reservations;
    private final ShopNumberServiceImpl numbers;
    private final SpecialOrderRequestServiceImpl specialOrders;
    private final ShopMessageServiceImpl messages;
    private final ApplicationEventPublisher events;

    OrderPlacementServiceImpl(
            CheckoutPricingServiceImpl pricing,
            ReservationService reservations,
            ShopNumberServiceImpl numbers,
            SpecialOrderRequestServiceImpl specialOrders,
            ShopMessageServiceImpl messages,
            ApplicationEventPublisher events) {
        this.pricing = pricing;
        this.reservations = reservations;
        this.numbers = numbers;
        this.specialOrders = specialOrders;
        this.messages = messages;
        this.events = events;
    }

    /**
     * Numero progressivo e link segreto di un ordine nuovo. Va chiesto prima di toccare la merce: chi
     * arriva insieme si mette in fila qui e i blocchi si prendono sempre nello stesso ordine.
     */
    ShopOrder.OrderHeader header(UUID storefrontId, String currency, String language, Instant now) {
        return new ShopOrder.OrderHeader(numbers.nextOrder(), randomToken(), storefrontId, currency, language, now);
    }

    static OrderCustomer customer(PlaceOrderRequest request) {
        return new OrderCustomer(
                request.email().trim().toLowerCase(Locale.ROOT),
                request.firstName().trim(),
                request.lastName().trim(),
                Strings.trimToNull(request.phone()));
    }

    static DeliveryMethod deliveryMethod(boolean needsDelivery, PlaceOrderRequest request) {
        if (!needsDelivery) {
            return DeliveryMethod.NONE;
        }
        if (request.deliveryMethod() == DeliveryMethod.NONE) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.SHIPPING_NOT_AVAILABLE, "Scegli la spedizione o il ritiro in sede");
        }
        if (request.deliveryMethod() == DeliveryMethod.SHIPPING && request.shippingAddress() == null) {
            throw new BusinessRuleException(EcommerceErrorCode.INVALID_ADDRESS, "Manca l'indirizzo di spedizione");
        }
        return request.deliveryMethod();
    }

    /** CAP e provincia sbagliati finirebbero sul pacco e in fattura: il cliente li corregge subito. */
    static void requireValidAddresses(DeliveryMethod method, PlaceOrderRequest request) {
        if (method == DeliveryMethod.SHIPPING) {
            requireValid(request.shippingAddress());
        }
        if (request.invoice() != null) {
            requireValid(request.invoice().address());
        }
    }

    private static void requireValid(@Nullable AddressDto address) {
        if (address == null) {
            return;
        }
        if (!PostalAddresses.isPostalCode(address.country(), address.postalCode())) {
            throw new BusinessRuleException(EcommerceErrorCode.INVALID_ADDRESS, "Il CAP non e' valido: controllalo");
        }
        String province = Strings.trimToNull(address.province());
        if (address.country().equals("IT") && province != null && !PostalAddresses.isItalianProvince(province)) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_ADDRESS, "La provincia non e' valida: scrivi la sigla, per esempio MI");
        }
    }

    /** Paese di destinazione: i prodotti virtuali seguono l'indirizzo di fatturazione, se c'e'. */
    static @Nullable String country(
            DeliveryMethod method, @Nullable AddressDto shipping, @Nullable InvoiceDetails invoice) {
        if (method == DeliveryMethod.NONE && invoice != null) {
            return invoice.getAddress().getCountry();
        }
        return shipping == null ? null : shipping.country();
    }

    /**
     * Fa proseguire l'ordine: pagamento differito (merce tenuta fino alla scadenza), alla consegna
     * (merce scaricata) oppure online (merce tenuta mentre il cliente paga). Restituisce i dati per
     * pagare nel browser, vuoti se il pagamento non e' online.
     */
    Map<String, String> startPayment(
            ShopOrder order,
            PaymentMethod method,
            @Nullable UUID reservationId,
            Storefront storefront,
            @Nullable String returnUrl,
            Instant now) {
        Map<String, String> config = pricing.configuration(method);
        String company = storefront.getCompanyName() != null ? storefront.getCompanyName() : storefront.getName();
        PaymentStart payment = method.start(
                new PaymentContext(
                        order.getNumber(),
                        order.getTotal(),
                        order.getCurrency(),
                        company,
                        order.getToken(),
                        returnUrl == null ? null : returnUrl.replace(TOKEN_PLACEHOLDER, order.getToken()),
                        order.getCustomer().getEmail()),
                config);
        if (payment.flow() == PaymentStart.PaymentFlow.ON_DELIVERY) {
            if (reservationId != null) {
                reservations.confirm(reservationId, order.getNumber());
            }
            order.awaitPayment(reservationId, null, Map.of());
            order.confirmWithoutPayment(payment.instructions());
            specialOrders.request(order);
            return Map.of();
        }
        Instant dueAt = payment.holdFor() == null ? null : now.plus(payment.holdFor());
        if (dueAt != null && reservationId != null) {
            reservations.extend(reservationId, dueAt);
        }
        order.awaitPayment(reservationId, dueAt, payment.instructions());
        if (payment.reference() != null) {
            order.linkPaymentReference(payment.reference());
        }
        return payment.action();
    }

    /**
     * La pagina dove torna il cliente dopo aver pagato: deve stare sul dominio del negozio (o su
     * localhost, in sviluppo) e contenere {@code {token}}, che diventa il segreto dell'ordine.
     */
    static @Nullable String returnUrl(@Nullable String url, String domain) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String trimmed = url.trim();
        try {
            URI uri = new URI(trimmed.replace(TOKEN_PLACEHOLDER, "token"));
            String scheme = uri.getScheme();
            String host = uri.getHost();
            boolean web = "https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme);
            boolean ownHost = host != null
                    && (host.equalsIgnoreCase(domain) || host.equals("localhost") || host.equals("127.0.0.1"));
            if (web && ownHost && trimmed.contains(TOKEN_PLACEHOLDER)) {
                return trimmed;
            }
        } catch (URISyntaxException e) {
            // segue l'errore sotto
        }
        throw new BusinessRuleException(
                EcommerceErrorCode.INVALID_RETURN_URL, "L'indirizzo di ritorno del pagamento non e' valido");
    }

    /** Un ordine da pagare online si conferma al cliente solo quando il pagamento riesce. */
    void announce(ShopOrder order, boolean confirmToCustomer, @Nullable UUID cartId) {
        events.publishEvent(new OrderPlaced(
                TenantContext.require(),
                order.getId(),
                order.getNumber(),
                order.getStatus(),
                order.getPaymentMethod(),
                cartId));
        if (!confirmToCustomer) {
            return;
        }
        Map<String, String> info = order.getPaymentInfo();
        String iban = info.getOrDefault("iban", "");
        messages.order(
                order,
                "order.placed",
                iban.isEmpty()
                        ? ""
                        : ShopMessageServiceImpl.text(
                                order,
                                "order.placed.transfer",
                                ShopMessageServiceImpl.amount(order, order.getTotal()),
                                iban,
                                info.getOrDefault("reference", order.getNumber())));
    }

    static @Nullable InvoiceDetails invoice(@Nullable InvoiceRequest request, @Nullable AddressDto shipping) {
        if (request == null) {
            return null;
        }
        String taxCode = Strings.trimToNull(request.taxCode());
        String vatId = Strings.trimToNull(request.vatId());
        taxCode = taxCode == null ? null : TaxIds.normalize(taxCode);
        vatId = vatId == null ? null : TaxIds.normalize(vatId);
        if (taxCode == null && vatId == null) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_INVOICE_DATA, "Per la fattura serve il codice fiscale o la partita IVA");
        }
        AddressDto address = request.address() != null ? request.address() : shipping;
        if (address == null) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_INVOICE_DATA, "Per la fattura serve l'indirizzo di fatturazione");
        }
        if (address.country().equals("IT")) {
            requireItalianCodes(taxCode, vatId);
        }
        return new InvoiceDetails(
                request.name().trim(),
                taxCode,
                vatId,
                upper(request.sdiCode()),
                Strings.trimToNull(request.pec()),
                toAddress(address));
    }

    /** Meglio fermarsi qui che farsi scartare la fattura: il cliente puo' ancora correggere. */
    private static void requireItalianCodes(@Nullable String taxCode, @Nullable String vatId) {
        if (vatId != null && !TaxIds.isVatId(vatId)) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_INVOICE_DATA, "La partita IVA non e' valida: controllala");
        }
        if (taxCode != null && !TaxIds.isTaxCode(taxCode)) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.INVALID_INVOICE_DATA, "Il codice fiscale non e' valido: controllalo");
        }
    }

    static OrderAddress toAddress(AddressDto address) {
        String province = Strings.trimToNull(address.province());
        boolean italian = address.country().equals("IT");
        return new OrderAddress(
                address.line().trim(),
                address.postalCode().trim(),
                address.city().trim(),
                italian ? upper(province) : province,
                address.country());
    }

    static String randomToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static @Nullable String upper(@Nullable String value) {
        String trimmed = Strings.trimToNull(value);
        return trimmed == null ? null : trimmed.toUpperCase(Locale.ROOT);
    }
}
