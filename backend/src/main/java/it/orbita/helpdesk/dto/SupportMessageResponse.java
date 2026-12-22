package it.orbita.helpdesk.dto;

import java.time.Instant;

/** @param automatic scritto dall'assistente automatico, non da una persona */
public record SupportMessageResponse(
        boolean fromStaff, boolean automatic, String authorName, String body, Instant sentAt) {}
