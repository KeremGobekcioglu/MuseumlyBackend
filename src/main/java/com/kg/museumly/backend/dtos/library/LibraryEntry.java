package com.kg.museumly.backend.dtos.library;

import com.kg.museumly.backend.dtos.artwork.ArtworkItem;
import java.time.Instant;

// sectionId: decided by the server, never null; "featured" = no section (shown only under "All").
// at: server time, for ordering only (never shown).
public record LibraryEntry(ArtworkItem artwork, String sectionId, Instant at) {}