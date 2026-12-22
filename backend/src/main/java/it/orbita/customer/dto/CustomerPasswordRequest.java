package it.orbita.customer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code token}: il segreto ricevuto via email. */
public record CustomerPasswordRequest(
        @NotBlank @Size(max = 100) String token,
        @NotNull @Size(min = 10, max = 72) String password) {

    /** Ne' la password ne' il segreto devono finire nei log. */
    @Override
    public String toString() {
        return "CustomerPasswordRequest[]";
    }
}
