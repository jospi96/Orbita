package it.orbita.marketplace.exception;

import java.io.Serial;

/** Un canale esterno ha rifiutato una richiesta o non risponde. Il messaggio si mostra all'azienda. */
public final class ChannelException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final boolean unavailable;

    private ChannelException(String message, boolean unavailable) {
        super(message);
        this.unavailable = unavailable;
    }

    /** Problema di un solo articolo: gli altri possono continuare. */
    public static ChannelException refused(String message) {
        return new ChannelException(message, false);
    }

    /** Credenziali rifiutate, troppe chiamate o servizio fermo: inutile insistere adesso. */
    public static ChannelException unavailable(String message) {
        return new ChannelException(message, true);
    }

    public boolean isUnavailable() {
        return unavailable;
    }
}
