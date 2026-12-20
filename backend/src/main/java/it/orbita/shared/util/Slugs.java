package it.orbita.shared.util;

import java.text.Normalizer;
import java.util.Locale;

/** Indirizzi leggibili: "T-shirt Nera L" diventa "t-shirt-nera-l". */
public final class Slugs {

    private Slugs() {}

    public static String of(String text) {
        String plain = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        String slug =
                plain.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
        return slug.isEmpty() ? "prodotto" : slug;
    }
}
