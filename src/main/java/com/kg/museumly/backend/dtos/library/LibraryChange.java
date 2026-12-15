package com.kg.museumly.backend.dtos.library;

// Strings, not enums: an unknown kind/op becomes one rejected item instead of a 400 for the whole batch.
public record LibraryChange(String kind, String op, String source, String sourceId) {}