package com.kg.museumly.backend.service;

import com.kg.museumly.backend.dtos.artwork.ArtworkItem;
import com.kg.museumly.backend.repository.ArtworkReader;
import org.springframework.stereotype.Service;

import java.util.Optional;

// One artwork by its public id. Empty = no such work, or not ACCEPTED (the controller answers 404).
@Service
public class ArtworkService {

    private final ArtworkReader reader;

    public ArtworkService(ArtworkReader reader) {
        this.reader = reader;
    }

    public Optional<ArtworkItem> find(String source, String sourceId)
    {
        return reader.find(source,sourceId);
    }
}
