package it.orbita.marketplace.util;

/** Testi per i canali esterni. */
public final class Texts {

    private Texts() {}

    /** Accorcia alla lunghezza massima, senza spezzare una parola se si puo'. */
    public static String cut(String text, int max) {
        if (text.length() <= max) {
            return text;
        }
        String cut = text.substring(0, max);
        int space = cut.lastIndexOf(' ');
        return (space > max / 2 ? cut.substring(0, space) : cut).strip();
    }

    /** Toglie i caratteri di controllo che un file XML non puo' contenere. */
    public static String xmlSafe(String text) {
        return text.codePoints()
                .filter(c -> c == '\t'
                        || c == '\n'
                        || c == '\r'
                        || c >= 0x20 && c <= 0xD7FF
                        || c >= 0xE000 && c != 0xFFFE && c != 0xFFFF)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
    }
}
