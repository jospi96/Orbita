package it.orbita.marketing.dto;

import it.orbita.marketing.model.NewsletterStatus;

/** Preferenze di un contatto, lette dal link nelle email; l'email e' coperta. */
public record ContactPreferences(String email, NewsletterStatus newsletter, boolean cartReminders) {}
