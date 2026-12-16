package com.kg.museumly.backend.dtos.library;

import java.util.List;

public record LibraryChangesResponse(long version, List<RejectedChange> rejected) {}
