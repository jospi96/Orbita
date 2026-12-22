package it.orbita.ecommerce.service.impl;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dto.AccountOrderResponse;
import it.orbita.ecommerce.dto.OrderResponse;
import it.orbita.ecommerce.entity.OrderLine;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.ecommerce.exception.EcommerceErrorCode;
import it.orbita.ecommerce.service.CustomerOrderService;
import it.orbita.ecommerce.service.OnlinePaymentService;
import it.orbita.ecommerce.service.ShopLinkService;
import it.orbita.shared.activity.ActivityLog;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.exception.ResourceNotFoundException;

/** Ordini del cliente: elenco dell'account e annullo entro il tempo concesso. */
@Service
@Transactional(readOnly = true)
class CustomerOrderServiceImpl implements CustomerOrderService {

    private static final int MAX_ORDERS = 100;

    private final ShopOrderRepository orders;
    private final CustomerAccountService accounts;
    private final OnlinePaymentService payments;
    private final OrderAdminServiceImpl admin;
    private final OrderViewServiceImpl views;
    private final ShopReturnServiceImpl returns;
    private final ShopLinkService links;
    private final ActivityLog activities;
    private final Clock clock;

    CustomerOrderServiceImpl(
            ShopOrderRepository orders,
            CustomerAccountService accounts,
            OnlinePaymentService payments,
            OrderAdminServiceImpl admin,
            OrderViewServiceImpl views,
            ShopReturnServiceImpl returns,
            ShopLinkService links,
            ActivityLog activities,
            Clock clock) {
        this.orders = orders;
        this.accounts = accounts;
        this.payments = payments;
        this.admin = admin;
        this.views = views;
        this.returns = returns;
        this.links = links;
        this.activities = activities;
        this.clock = clock;
    }

    @Override
    public List<AccountOrderResponse> ofAccount(@Nullable String session) {
        CustomerIdentity account = accounts.require(session);
        return orders.ofAccount(account.id(), account.verifiedEmail(), Limit.of(MAX_ORDERS)).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public OrderResponse cancel(String domain, String orderToken) {
        // Blocca l'ordine, controlla che sia di questo negozio e chiede al provider se un pagamento
        // online e' appena arrivato: in quel caso l'annullo deve anche rimborsarlo.
        payments.confirm(domain, orderToken);
        ShopOrder order =
                orders.lockByToken(orderToken).orElseThrow(() -> new ResourceNotFoundException("Ordine", "***"));
        if (views.cancellableUntil(order) == null) {
            throw new BusinessRuleException(
                    EcommerceErrorCode.CANCEL_NOT_ALLOWED,
                    "Questo ordine non si puo' piu' annullare: apri una richiesta di assistenza");
        }
        Instant now = clock.instant();
        order.addNote("Annullo chiesto dal cliente", now);
        admin.cancel(order, false);
        activities.record("ORDER_CANCELLED", "Ordine " + order.getNumber() + " annullato dal cliente");
        return views.toResponse(order);
    }

    private AccountOrderResponse toResponse(ShopOrder order) {
        boolean returnable = returns.isReturnable(order);
        return new AccountOrderResponse(
                order.getNumber(),
                order.getToken(),
                order.getStatus(),
                views.customerStatusName(order),
                order.getPlacedAt(),
                order.getTotal(),
                order.getCurrency(),
                order.getLines().stream().mapToInt(OrderLine::getQuantity).sum(),
                views.cancellableUntil(order),
                returnable,
                returnable ? returns.returnUntil(order) : null,
                links.page(order.getStorefrontId(), "/order/" + order.getToken())
                        .orElse(null));
    }
}
