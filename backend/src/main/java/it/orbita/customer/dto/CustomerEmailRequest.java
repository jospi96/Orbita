package it.orbita.customer.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CustomerEmailRequest(
        @NotBlank @Email @Size(max = 200) String email) {}
