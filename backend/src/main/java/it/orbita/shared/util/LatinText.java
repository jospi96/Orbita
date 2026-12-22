package it.orbita.shared.util;

import java.text.Normalizer;
import java.util.regex.Pattern;

/** Testi per i documenti: il tracciato della fattura elettronica e i font del PDF ammettono solo Latin-1. */
public final class LatinText {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final int LAST_LATIN = 0xFF;

    private LatinText() {}

    /** Toglie gli a capo, semplifica gli accenti fuori da Latin-1 e sostituisce il resto con "?". */
    public static String clean(String value) {
        StringBuilder clean = new StringBuilder(value.length());
        value.strip().replaceAll("[\\s\\p{Cntrl}]+", " ").codePoints().forEach(character -> {
            if (character <= LAST_LATIN) {
                clean.appendCodePoint(character);
                return;
            }
            clean.append(simplify(Character.toString(character)));
        });
        return clean.toString();
    }

    private static String simplify(String character) {
        String special = switch (character) {
            case "\u20AC" -> "EUR";
            case "\u2018", "\u2019" -> "'";
            case "\u201C", "\u201D" -> "\"";
            case "\u2013", "\u2014" -> "-";
            case "\u2026" -> "...";
            case "\u0141" -> "L";
            case "\u0142" -> "l";
            default -> "";
        };
        if (!special.isEmpty()) {
            return special;
        }
        String plain = MARKS.matcher(Normalizer.normalize(character, Normalizer.Form.NFKD))
                .replaceAll("");
        return !plain.isEmpty() && plain.chars().allMatch(c -> c <= LAST_LATIN) ? plain : "?";
    }
}
