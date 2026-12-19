package it.orbita.appearance.config;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;

/**
 * Storage delle immagini caricate.
 *
 * @param directory cartella dei file con lo storage locale
 * @param maxSize dimensione massima di un'immagine
 */
@ConfigurationProperties("orbita.media")
public record MediaProperties(
        @DefaultValue(".local-media") Path directory,
        @DefaultValue("2MB") DataSize maxSize) {}
