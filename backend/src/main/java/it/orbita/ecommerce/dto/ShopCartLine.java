package it.orbita.ecommerce.dto;

import java.util.List;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.ecommerce.model.AvailabilityStatus;
import it.orbita.product.dto.PublicOption;

/** Riga del carrello; se la variante non si puo' piu' vendere {@code availability} e' OUT_OF_STOCK. */
public record ShopCartLine(
        UUID variantId,
        String productCode,
        String title,
        String slug,
        String variantCode,
        List<PublicOption> options,
        @Nullable String imageUrl,
        int quantity,
        ShopPrice unitPrice,
        ShopPrice lineTotal,
        AvailabilityStatus availability) {}
