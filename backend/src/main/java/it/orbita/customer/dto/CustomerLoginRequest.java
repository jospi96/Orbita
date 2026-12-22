package it.orbita.customer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CustomerLoginRequest(
        @NotBlank @Size(max = 200) String email,
        @NotBlank @Size(max = 200) String password) {

    /** La password non deve finire nei log. */
    @Override
    public String toString() {
        return "CustomerLoginRequest[email=" + email + "]";
    }
}
