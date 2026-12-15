package com.kg.museumly.backend.dtos.library;

import java.util.List;

// Newest first in both lists. version = users.library_version, also sent as the ETag.
public record LibraryResponse(long version, List<LibraryEntry> favorites, List<LibraryEntry> shares) {}