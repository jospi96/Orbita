package it.orbita.marketing.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CampaignTestRequest(
        @NotBlank @Email @Size(max = 200) String email) {}
