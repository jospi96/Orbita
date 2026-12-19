package it.orbita.appearance.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registra le proprieta' {@code orbita.media.*} del modulo aspetto. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(MediaProperties.class)
class AppearanceConfig {}
