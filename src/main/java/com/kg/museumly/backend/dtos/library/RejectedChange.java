package com.kg.museumly.backend.dtos.library;

// index = position in the request; the rest echoes the change so the app can find its row.
public record RejectedChange(int index, String kind, String op, String source, String sourceId, String reason) {}
