package it.orbita.ecommerce.event;

import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.modulith.events.Externalized;

import it.orbita.customer.model.ContactChannel;

/**
 * Messaggio gia' scritto per un cliente del negozio (conferma d'ordine, spedizione, nuova password...).
 * Il modulo Notifiche lo mette in coda sui canali indicati.
 *
 * @param referenceId ordine o account a cui si riferisce
 */
@Externalized("orbita.ecommerce.shop-message-requested::#{tenantId()}")
public record ShopMessageRequested(
        UUID tenantId,
        UUID referenceId,
        String recipientName,
        @Nullable String email,
        @Nullable String phone,
        Set<ContactChannel> channels,
        String subject,
        String body) {}
