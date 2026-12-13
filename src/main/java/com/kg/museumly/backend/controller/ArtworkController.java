package com.kg.museumly.backend.controller;

import com.kg.museumly.backend.dtos.artwork.ArtworkItem;
import com.kg.museumly.backend.exception.ApiException;
import com.kg.museumly.backend.service.ArtworkService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/artworks")
public class ArtworkController {

    private final ArtworkService service;

    public ArtworkController(ArtworkService service) {
        this.service = service;
    }

    @GetMapping("/{source}/{sourceId}")
    public ArtworkItem artwork(
            @PathVariable String source,
            @PathVariable String sourceId
    )
    {
        return service.find(source,sourceId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ARTWORK_NOT_FOUND", "No such artwork"));
    }
}
