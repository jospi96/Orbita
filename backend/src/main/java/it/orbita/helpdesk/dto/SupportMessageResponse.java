package it.orbita.helpdesk.dto;

import java.time.Instant;

public record SupportMessageResponse(boolean fromStaff, String authorName, String body, Instant sentAt) {}
