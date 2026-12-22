package it.orbita.marketplace.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import it.orbita.inventory.dto.ReservationLineRequest;
import it.orbita.inventory.dto.ReservationRequest;
import it.orbita.inventory.service.ReservationService;
import it.orbita.marketplace.channel.ExternalSale;
import it.orbita.marketplace.dao.ListingRepository;
import it.orbita.marketplace.dao.MarketplaceSaleRepository;
import it.orbita.marketplace.entity.Listing;
import it.orbita.marketplace.entity.MarketplaceSale;
import it.orbita.marketplace.model.SaleStatus;
import it.orbita.marketplace.util.Texts;
import it.orbita.shared.exception.BusinessRuleException;
import it.orbita.shared.tenancy.TenantTransactions;

/**
 * Scarica dal magazzino la merce venduta sui marketplace. Ogni riga si registra una volta sola, anche se
 * il canale la ripete; se la merce non basta la vendita resta segnata come problema da risolvere a mano.
 */
@Service
@Transactional(readOnly = true)
class MarketplaceSalesServiceImpl {

    private static final Logger LOG = LoggerFactory.getLogger(MarketplaceSalesServiceImpl.class);

    private final MarketplaceSaleRepository sales;
    private final ListingRepository listings;
    private final ReservationService reservations;
    private final TenantTransactions transactions;

    MarketplaceSalesServiceImpl(
            MarketplaceSaleRepository sales,
            ListingRepository listings,
            ReservationService reservations,
            TenantTransactions transactions) {
        this.sales = sales;
        this.listings = listings;
        this.reservations = reservations;
        this.transactions = transactions;
    }

    /** Una transazione per riga: chiamarlo fuori da una transazione. */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void register(UUID tenantId, UUID channelId, String channelName, ExternalSale line) {
        Optional<MarketplaceSale> known = transactions.inTenant(
                tenantId, () -> sales.findByChannelIdAndOrderIdAndLineId(channelId, line.orderId(), line.lineId()));
        if (known.isEmpty() && !line.cancelled() && line.quantity() > 0) {
            try {
                transactions.inTenant(tenantId, () -> sell(channelId, channelName, line));
            } catch (BusinessRuleException e) {
                // La transazione dello scarico e' annullata: resta solo la segnalazione.
                transactions.inTenant(tenantId, () -> report(channelId, line, String.valueOf(e.getMessage())));
            }
        } else if (known.isPresent() && line.cancelled() && known.get().getStatus() != SaleStatus.CANCELLED) {
            transactions.inTenant(tenantId, () -> cancel(known.get().getId(), channelName));
        }
    }

    private MarketplaceSale sell(UUID channelId, String channelName, ExternalSale line) {
        UUID variantId = variant(channelId, line.sku());
        MarketplaceSale sale = newSale(channelId, line);
        if (variantId == null) {
            sale.problem(null, "Il codice " + line.sku() + " non corrisponde a un prodotto pubblicato da Orbita");
            return sales.save(sale);
        }
        String reference = reference(channelName, line.orderId());
        UUID reservation = reservations
                .reserve(new ReservationRequest(
                        reference, List.of(new ReservationLineRequest(variantId, line.quantity()))))
                .id();
        reservations.confirm(reservation, reference);
        sale.applied(variantId, reservation);
        return sales.save(sale);
    }

    private MarketplaceSale report(UUID channelId, ExternalSale line, String problem) {
        LOG.info("Vendita {} non scaricata dal magazzino: {}", line.orderId(), problem);
        MarketplaceSale sale = newSale(channelId, line);
        sale.problem(variant(channelId, line.sku()), problem);
        return sales.save(sale);
    }

    private MarketplaceSale cancel(UUID saleId, String channelName) {
        MarketplaceSale sale = sales.findById(saleId).orElseThrow();
        if (sale.getStatus() == SaleStatus.APPLIED && sale.getReservationId() != null && sale.getVariantId() != null) {
            reservations.restock(
                    sale.getReservationId(),
                    reference(channelName, sale.getOrderId()),
                    Map.of(sale.getVariantId(), sale.getQuantity()),
                    null,
                    "Ordine annullato su " + channelName);
        }
        sale.cancelled();
        return sale;
    }

    private @Nullable UUID variant(UUID channelId, String sku) {
        return listings.findByChannelIdAndSku(channelId, sku)
                .map(Listing::getVariantId)
                .orElse(null);
    }

    private static MarketplaceSale newSale(UUID channelId, ExternalSale line) {
        return new MarketplaceSale(
                channelId,
                line.orderId(),
                line.lineId(),
                Texts.cut(line.sku(), 100),
                line.quantity(),
                line.orderedAt());
    }

    private static String reference(String channelName, String orderId) {
        return Texts.cut(channelName + " " + orderId, 64);
    }
}
