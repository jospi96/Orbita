package it.orbita;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Punto di ingresso di Orbita. Ogni package diretto sotto {@code it.orbita} e' un modulo Spring Modulith. */
@SpringBootApplication
public class OrbitaApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrbitaApplication.class, args);
    }
}
