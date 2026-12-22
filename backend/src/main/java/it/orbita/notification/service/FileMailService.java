package it.orbita.notification.service;

import it.orbita.notification.dto.FileMail;

/** Email con allegato scritte dagli altri moduli. */
public interface FileMailService {

    /** Mette l'email in coda nella transazione di chi chiama; parte al prossimo giro di invii. */
    void queue(FileMail mail);
}
