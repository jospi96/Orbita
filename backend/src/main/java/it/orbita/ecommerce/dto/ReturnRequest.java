package it.orbita.ecommerce.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.Nullable;

public record ReturnRequest(
        @NotBlank @Size(max = 200) String reason,
        @Nullable @Size(max = 1000) String note,
        @NotEmpty @Size(max = 100) List<@Valid ReturnItem> lines) {

    public record ReturnItem(@Min(0) int orderLine, @Min(1) int quantity) {}
}
