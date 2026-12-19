package it.orbita.appearance.storage;

/**
 * Dove finiscono i file delle immagini. Oggi su disco; uno storage cloud (S3, Azure Blob) sara'
 * un'altra implementazione di questa interfaccia.
 */
public interface MediaStorage {

    void store(String key, byte[] bytes);

    byte[] load(String key);
}
