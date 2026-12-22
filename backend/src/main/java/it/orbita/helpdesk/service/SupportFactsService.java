package it.orbita.helpdesk.service;

import java.util.List;

/**
 * La implementa il modulo che ha informazioni utili a rispondere alle domande standard. Solo cose gia'
 * pubbliche: arrivano a un servizio esterno e a chiunque scriva nella chat.
 */
public interface SupportFactsService {

    /** Frasi in italiano sull'azienda corrente, es. "Piega: 20.00 euro, 30 minuti"; vuota se non c'e' nulla. */
    List<String> facts();
}
