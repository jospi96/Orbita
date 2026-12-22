package it.orbita.marketing.dto;

/**
 * Cosa offre il negozio.
 *
 * @param newsletter se si puo' chiedere l'iscrizione
 * @param cartReminders se al checkout si puo' accettare il promemoria del carrello
 */
public record NewsletterInfo(boolean newsletter, boolean cartReminders) {}
