package it.orbita.inventory.service;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.jspecify.annotations.Nullable;

import it.orbita.inventory.dto.LoanRequest;
import it.orbita.inventory.dto.LoanStock;
import it.orbita.inventory.dto.LoanedPiece;
import it.orbita.inventory.dto.SerialResponse;

/**
 * Pezzi dati in uso alle persone dell'azienda: si mettono da parte senza scadenza, si consegnano e
 * rientrano. Guarda tutti i magazzini attivi, anche quelli che non vendono online.
 */
public interface LoanService {

    /** Le varianti che esistono, con i pezzi liberi. */
    List<LoanStock> stock(Collection<UUID> variantIds);

    /** Articoli fisici del catalogo che contengono il testo. */
    List<LoanStock> search(@Nullable String query);

    /** I numeri di serie in magazzino di un articolo. */
    List<SerialResponse> freeSerials(UUID variantId);

    /** Mette da parte un pezzo finche' non si consegna o si rilascia; vuoto se non ce n'e' uno libero. */
    Optional<UUID> hold(UUID variantId, String reference);

    void release(UUID holdId);

    LoanedPiece lend(LoanRequest request);

    /** Il pezzo torna in magazzino, pronto per un'altra persona. */
    void takeBack(LoanedPiece piece, String note);

    /** Il pezzo e' perso o rotto: non torna in magazzino. */
    void writeOff(LoanedPiece piece);

    /**
     * Chiede di comprare un pezzo che manca: bozza d'ordine al fornitore dell'articolo, o voce tra gli
     * articoli da ordinare del riordino se non c'e' un fornitore. Restituisce dove trovarlo, da mostrare.
     */
    String order(UUID variantId, String reference);
}
