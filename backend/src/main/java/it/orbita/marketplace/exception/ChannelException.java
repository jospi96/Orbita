package it.orbita.marketplace.exception;

import java.io.Serial;

/** Un canale esterno ha rifiutato una richiesta o non risponde. Il messaggio si mostra all'azienda. */
public final class ChannelException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final boolean unavailable;
    private final boolean forbidden;

    private ChannelException(String message, boolean unavailable, boolean forbidden) {
        super(message);
        this.unavailable = unavailable;
        this.forbidden = forbidden;
    }

    /** Problema di un solo articolo: gli altri possono continuare. */
    public static ChannelException refused(String message) {
        return new ChannelException(message, false, false);
    }

    /** Credenziali rifiutate, troppe chiamate o servizio fermo: inutile insistere adesso. */
    public static ChannelException unavailable(String message) {
        return new ChannelException(message, true, false);
    }

    /** Credenziali giuste ma senza il permesso per questa richiesta. */
    public static ChannelException forbidden(String message) {
        return new ChannelException(message, true, true);
    }

    public boolean isForbidden() {
        return forbidden;
    }

    public boolean isUnavailable() {
        return unavailable;
    }
}
