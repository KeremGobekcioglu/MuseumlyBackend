package com.kg.museumly.backend.controller;

import com.kg.museumly.backend.dtos.library.LibraryChangesRequest;
import com.kg.museumly.backend.dtos.library.LibraryChangesResponse;
import com.kg.museumly.backend.dtos.library.LibraryResponse;
import com.kg.museumly.backend.service.LibraryService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/me/library")
public class LibraryController {

    // One user's data: no shared cache (edge, proxy) may keep a copy.
    private static final CacheControl PRIVATE = CacheControl.noStore().cachePrivate();

    private final LibraryService service;

    public LibraryController(LibraryService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<LibraryResponse> library(
            @AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch
    )
    {
        UUID userId = UUID.fromString(jwt.getSubject());
        String etag = etag(service.version(userId));
        if (etag.equals(withoutWeakPrefix(ifNoneMatch))) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etag).cacheControl(PRIVATE).build();
        }
        LibraryResponse body = service.library(userId);
        return ResponseEntity.ok().eTag(etag(body.version())).cacheControl(PRIVATE).body(body);
    }

    @PostMapping("/changes")
    public ResponseEntity<LibraryChangesResponse> changes(
            @AuthenticationPrincipal Jwt jwt,
            @RequestBody LibraryChangesRequest request
    )
    {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok().cacheControl(PRIVATE).body(service.apply(userId, request.changes()));
    }

    private static String etag(long version) {
        return "\"" + version + "\"";
    }

    // An edge that compresses the answer may turn "7" into W/"7"; the version is the same.
    private static String withoutWeakPrefix(String header) {
        if (header == null) {
            return null;
        }
        String trimmed = header.trim();
        return trimmed.startsWith("W/") ? trimmed.substring(2) : trimmed;
    }
}
