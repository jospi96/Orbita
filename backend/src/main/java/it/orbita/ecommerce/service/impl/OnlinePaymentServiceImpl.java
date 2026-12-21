package it.orbita.ecommerce.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.entity.Storefront;
import it.orbita.ecommerce.model.OrderStatus;
import it.orbita.ecommerce.payment.PaymentMethod;
import it.orbita.ecommerce.payment.PaymentStatus;
import it.orbita.ecommerce.service.OnlinePaymentService;
import it.orbita.extension.service.ExtensionService;
import it.orbita.shared.exception.ResourceNotFoundException;

/**
 * Ritorno del cliente e webhook portano allo stesso risultato: l'ordine si blocca, si ricontrolla lo
 * stato e si segna pagato una volta sola. Un pagamento online fallito lascia l'ordine in attesa: il
 * cliente puo' riprovare finche' la merce e' prenotata, poi l'annullo automatico la libera.
 */
@Service
@Transactional
class OnlinePaymentServiceImpl implements OnlinePaymentService {

    private static final Logger LOG = LoggerFactory.getLogger(OnlinePaymentServiceImpl.class);

    private final ShopOrderRepository orders;
    private final ShopSupportServiceImpl support;
    private final ExtensionService extensions;
    private final OrderSettlementServiceImpl settlement;
    private final OrderViewServiceImpl views;
    private final Map<String, PaymentMethod> methods;

    OnlinePaymentServiceImpl(
            ShopOrderRepository orders,
            ShopSupportServiceImpl support,
            ExtensionService extensions,
            OrderSettlementServiceImpl settlement,
            OrderViewServiceImpl views,
            List<PaymentMethod> methods) {
        this.orders = orders;
        this.support = support;
        this.extensions = extensions;
        this.settlement = settlement;
        this.views = views;
        this.methods = methods.stream().collect(Collectors.toMap(PaymentMethod::code, Function.identity()));
    }

    @Override
    public OrderResponse confirm(String domain, String orderToken) {
        Storefront storefront = support.storefront(domain);
        ShopOrder order = orders.lockByToken(orderToken)
                .filter(found -> found.getStorefrontId().equals(storefront.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Ordine", "***"));
        String reference = order.getPaymentReference();
        PaymentMethod method = methods.get(order.getPaymentMethod());
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT || reference == null || method == null) {
            return views.toResponse(order);
        }
        Optional<Map<String, String>> config = extensions.configuration(method.code());
        if (config.isPresent() && method.confirm(reference, config.get()) == PaymentStatus.PAID) {
            settlement.settlePaid(order);
        }
        return views.toResponse(order);
    }

    @Override
    public void webhook(String domain, String paymentMethod, Map<String, String> headers, String body) {
        support.storefront(domain);
        PaymentMethod method = methods.get(paymentMethod);
        Optional<Map<String, String>> config =
                method == null ? Optional.empty() : extensions.configuration(method.code());
        if (method == null || config.isEmpty()) {
            throw new ResourceNotFoundException("Metodo di pagamento", paymentMethod);
        }
        method.paidByWebhook(headers, body, config.get())
                .flatMap(reference -> orders.findByPaymentMethodAndPaymentReference(method.code(), reference))
                .ifPresent(order -> {
                    if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
                        settlement.settlePaid(order);
                    } else if (order.getStatus() == OrderStatus.CANCELLED) {
                        LOG.warn(
                                "Pagamento online arrivato per l'ordine annullato {}: va rimborsato",
                                order.getNumber());
                    }
                });
    }
}
