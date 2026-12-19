package it.orbita.appearance.util;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

import it.orbita.appearance.model.MediaKind;

/**
 * Riconosce il formato dai primi byte del file, senza fidarsi dell'estensione o del Content-Type
 * dichiarato dal browser. SVG non e' ammesso: puo' contenere script.
 */
public final class ImageFormats {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] ICO = {0x00, 0x00, 0x01, 0x00};
    private static final byte[] RIFF = "RIFF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] WEBP = "WEBP".getBytes(StandardCharsets.US_ASCII);

    private ImageFormats() {}

    /** Content type dell'immagine, se il formato e' ammesso per quell'uso. */
    public static Optional<String> detect(byte[] bytes, MediaKind kind) {
        if (startsWith(bytes, PNG, 0)) {
            return Optional.of("image/png");
        }
        if (startsWith(bytes, JPEG, 0)) {
            return Optional.of("image/jpeg");
        }
        if (startsWith(bytes, RIFF, 0) && startsWith(bytes, WEBP, 8)) {
            return Optional.of("image/webp");
        }
        if (kind == MediaKind.FAVICON && startsWith(bytes, ICO, 0)) {
            return Optional.of("image/x-icon");
        }
        return Optional.empty();
    }

    private static boolean startsWith(byte[] bytes, byte[] prefix, int offset) {
        return bytes.length >= offset + prefix.length
                && Arrays.equals(bytes, offset, offset + prefix.length, prefix, 0, prefix.length);
    }
}
