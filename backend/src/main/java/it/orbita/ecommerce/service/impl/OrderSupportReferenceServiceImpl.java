package it.orbita.ecommerce.service.impl;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.customer.dto.CustomerIdentity;
import it.orbita.ecommerce.dao.ShopOrderRepository;
import it.orbita.ecommerce.entity.ShopOrder;
import it.orbita.helpdesk.dto.SupportReference;
import it.orbita.helpdesk.model.SupportTopic;
import it.orbita.helpdesk.service.SupportReferenceService;

/** Ordini su cui il cliente puo' chiedere assistenza: gli stessi che vede nel suo account. */
@Service
@Transactional(readOnly = true)
class OrderSupportReferenceServiceImpl implements SupportReferenceService {

    private final ShopOrderRepository orders;

    OrderSupportReferenceServiceImpl(ShopOrderRepository orders) {
        this.orders = orders;
    }

    @Override
    public SupportTopic topic() {
        return SupportTopic.ORDER;
    }

    @Override
    public Optional<SupportReference> find(CustomerIdentity customer, String reference) {
        return orders.findByToken(reference)
                .filter(order -> belongsTo(order, customer))
                .map(order -> new SupportReference(order.getId(), "Ordine " + order.getNumber()));
    }

    private static boolean belongsTo(ShopOrder order, CustomerIdentity customer) {
        return customer.id().equals(order.getAccountId())
                || (customer.verifiedEmail() != null
                        && customer.verifiedEmail().equals(order.getCustomer().getEmail()));
    }
}
