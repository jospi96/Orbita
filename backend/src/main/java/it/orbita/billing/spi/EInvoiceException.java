package it.orbita.billing.spi;

import java.io.Serial;

import it.orbita.billing.exception.BillingErrorCode;
import it.orbita.shared.exception.BusinessRuleException;

/** Trasmissione non riuscita. */
public class EInvoiceException extends BusinessRuleException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final boolean fileRefused;

    /**
     * @param fileRefused vero se e' sbagliato il file (riprovare non serve, va corretto il documento);
     *     falso per un problema passeggero o di credenziali
     */
    public EInvoiceException(String message, boolean fileRefused) {
        super(BillingErrorCode.PROVIDER_FAILED, message);
        this.fileRefused = fileRefused;
    }

    public boolean isFileRefused() {
        return fileRefused;
    }
}
