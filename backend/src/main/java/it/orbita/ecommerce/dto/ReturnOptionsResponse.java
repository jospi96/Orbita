package it.orbita.ecommerce.dto;

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Cosa puo' rendere il cliente di un ordine.
 *
 * @param allowed se in questo momento si puo' chiedere un reso
 * @param until ultimo giorno utile; nullo finche' l'ordine non risulta consegnato
 */
public record ReturnOptionsResponse(
        boolean allowed,
        @Nullable Instant until,
        @Nullable String instructions,
        List<ReturnableLine> lines,
        List<ShopReturnResponse> returns) {

    /** {@code quantity}: pezzi non ancora compresi in un altro reso. */
    public record ReturnableLine(
            int orderLine, String title, @Nullable String label, int quantity) {}
}
