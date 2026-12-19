package it.orbita.appearance.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.stereotype.Component;

import it.orbita.appearance.config.MediaProperties;

/** Storage su disco locale, nella cartella {@code orbita.media.directory}. */
@Component
class LocalMediaStorage implements MediaStorage {

    private final Path root;

    LocalMediaStorage(MediaProperties properties) {
        this.root = properties.directory().toAbsolutePath().normalize();
    }

    @Override
    public void store(String key, byte[] bytes) {
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes);
        } catch (IOException e) {
            throw new UncheckedIOException("Salvataggio dell'immagine non riuscito", e);
        }
    }

    @Override
    public byte[] load(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException("Lettura dell'immagine non riuscita", e);
        }
    }

    /** Le chiavi le genera il service; il controllo evita comunque di uscire dalla cartella. */
    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Chiave non valida: " + key);
        }
        return path;
    }
}
