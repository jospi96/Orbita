package it.orbita.billing.service;

/** Scambio automatico con gli intermediari, per tutte le aziende. */
public interface SdiExchangeService {

    /** Invia i documenti in attesa; restituisce quanti ne sono partiti. */
    int sendDue();

    /** Chiede l'esito dei documenti inviati; restituisce quanti ne hanno ricevuto uno. */
    int refreshDue();
}
