package com.kg.museumly.backend.controller;

import com.kg.museumly.backend.dtos.artwork.ArtworkListPage;
import com.kg.museumly.backend.exception.ApiException;
import com.kg.museumly.backend.service.ArtworkListService;
import com.kg.museumly.backend.service.ArtworkListService.Direction;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@RestController
@RequestMapping("/artwork-lists")
public class ArtworkListController {

    private static final int DEFAULT_SIZE = 20, MIN_SIZE = 1, MAX_SIZE = 50;
    private final ArtworkListService service;


    public ArtworkListController(ArtworkListService service) {
        this.service = service;
    }

    @GetMapping("/{listId}")
    public ArtworkListPage list(
            @PathVariable String listId,
            @RequestParam(required = false) Integer after,
            @RequestParam(required = false) Integer before,
            @RequestParam(required = false) Integer size
    )
    {
        Paging paging = paging(after, before, size);
        return orNotFound(
                service.listPage(listId, paging.direction(), paging.position(), paging.size())
        );
    }
    @GetMapping("/{listId}/eras/{eraId}")
    public ArtworkListPage eraList(
            @PathVariable String listId,
            @PathVariable String eraId,
            @RequestParam(required = false) Integer after,
            @RequestParam(required = false) Integer before,
            @RequestParam(required = false) Integer size
    )
    {
        Paging paging = paging(after, before, size);
        return orNotFound(
                service.eraListPage(listId, eraId, paging.direction(), paging.position(), paging.size())
        );
    }


    // The query string turned into one direction, one position and one size.
    private record Paging(Direction direction, int position, int size) {}

    private static Paging paging(Integer after, Integer before, Integer size) {
        if (after != null && before != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGING",
                    "Send after or before, not both");
        }
        if ((after != null && after < 0) || (before != null && before < 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_POSITION",
                    "after and before must not be negative");
        }
        if (size != null && (size < MIN_SIZE || size > MAX_SIZE)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SIZE",
                    "size must be between 1 and 50");
        }
        int pageSize = size == null ? DEFAULT_SIZE : size;
        if(before != null)
        {
            return new Paging(Direction.BEFORE, before, pageSize);
        }
        // Neither sent = start of the list: positions begin at 1, so "after 0".
        int position = after == null ? 0 : after;
        return new Paging(Direction.AFTER, position, pageSize);
    }

    private static ArtworkListPage orNotFound(Optional<ArtworkListPage> page) {
        if (page.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "LIST_NOT_FOUND", "No such list");
        }
        return page.get();
    }
}
