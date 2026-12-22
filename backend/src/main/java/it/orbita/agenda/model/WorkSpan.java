package it.orbita.agenda.model;

/** Minuti dall'inizio dell'appuntamento, [from, to), in cui l'operatore e' occupato. Fuori c'e' la posa. */
public record WorkSpan(int from, int to) {}
