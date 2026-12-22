package it.orbita.ecommerce.service.impl;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.customer.service.CustomerAccountService;
import it.orbita.ecommerce.dao.CartRepository;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.dto.AbandonedCart;
import it.orbita.ecommerce.dto.ShopCart;
import it.orbita.ecommerce.entity.Cart;
import it.orbita.ecommerce.service.CartRecoveryService;
import it.orbita.shared.exception.ResourceNotFoundException;

@Service
@Transactional(readOnly = true)
class CartRecoveryServiceImpl implements CartRecoveryService {

    private final CartRepository carts;
    private final CustomerAccountService accounts;
    private final ShopOrderRepository orders;
    private final ShopCartServiceImpl cartViews;

    CartRecoveryServiceImpl(
            CartRepository carts,
            CustomerAccountService accounts,
            ShopOrderRepository orders,
            ShopCartServiceImpl cartViews) {
        this.carts = carts;
        this.accounts = accounts;
        this.orders = orders;
        this.cartViews = cartViews;
    }

    @Override
    public List<UUID> idle(Instant from, Instant to, int max) {
        // La scadenza e' sempre l'ultima modifica piu' la durata: basta spostare il periodo.
        return carts.idle(from.plus(Cart.LIFETIME), to.plus(Cart.LIFETIME), Limit.of(max));
    }

    @Override
    public Optional<AbandonedCart> find(UUID cartId) {
        return carts.findById(cartId)
                .flatMap(cart -> contact(cart).map(contact -> {
                    ShopCart view = cartViews.view(cart);
                    return new AbandonedCart(
                            cart.getId(),
                            cart.getToken(),
                            cart.getStorefrontId(),
                            cart.getLanguage(),
                            contact.email(),
                            contact.firstName(),
                            cart.getChangedAt(),
                            view.lines(),
                            view.subtotal());
                }))
                .filter(cart -> !cart.lines().isEmpty());
    }

    @Override
    public BigDecimal orderTotal(UUID orderId) {
        return orders.findById(orderId)
                .map(order -> order.getTotals().getTotalEur())
                .orElseThrow(() -> new ResourceNotFoundException("Ordine", orderId));
    }

    private record Contact(String email, @Nullable String firstName) {}

    private Optional<Contact> contact(Cart cart) {
        UUID accountId = cart.getAccountId();
        Optional<Contact> account = accountId == null
                ? Optional.empty()
                : accounts.findById(accountId)
                        .filter(CustomerIdentity::emailVerified)
                        .map(found -> new Contact(found.email(), found.firstName()));
        return account.or(() -> cart.getContactEmail() == null
                ? Optional.empty()
                : Optional.of(new Contact(cart.getContactEmail(), cart.getContactName())));
    }
}
