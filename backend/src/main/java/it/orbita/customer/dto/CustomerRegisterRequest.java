package it.orbita.customer.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

public record CustomerRegisterRequest(
        @NotBlank @Email @Size(max = 200) String email,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Nullable @Size(max = 50) String phone,
        @NotNull @Size(min = 10, max = 72) String password) {

    /** La password non deve finire nei log. */
    @Override
    public String toString() {
        return "CustomerRegisterRequest[email=" + email + "]";
    }
}
