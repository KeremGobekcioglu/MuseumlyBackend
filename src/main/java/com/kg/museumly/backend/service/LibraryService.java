package com.kg.museumly.backend.service;

import com.kg.museumly.backend.dtos.artwork.ArtworkItem;
import com.kg.museumly.backend.dtos.library.*;
import com.kg.museumly.backend.exception.ApiException;
import com.kg.museumly.backend.placement.ListKeys;
import com.kg.museumly.backend.repository.LibraryRepository;
import com.kg.museumly.backend.repository.LibraryRepository.ArtworkRef;
import com.kg.museumly.backend.repository.LibraryRepository.LibraryRow;
import com.kg.museumly.backend.section.Section;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

// A user's favorites and shares: full read, and batch writes in the order the app sends them.
@Service
public class LibraryService {

    public static final int MAX_CHANGES = 100;

    private static final String FAVORITE = "favorite";
    private static final String SHARE = "share";
    private static final String ADD = "add";
    private static final String REMOVE = "remove";

    private final LibraryRepository repository;

    public LibraryService(LibraryRepository repository) {
        this.repository = repository;
    }

    public long version(UUID userId) {
        return repository.version(userId).orElseThrow(LibraryService::userNotFound);
    }

    // Version first, lists second. A write landing in between makes the lists newer than the version:
    // that only costs one extra download on the next pull. The other order would let the app store a
    // version newer than its lists, and the next pull would answer 304 and hide the change.
    @Transactional(readOnly = true)
    public LibraryResponse library(UUID userId)
    {
        long version = version(userId);
        return new LibraryResponse(version,entries(repository.favorites(userId)),entries(repository.shares(userId)) );
    }

    // One transaction and one version bump per batch. Bad items are skipped and listed; the rest is written.
    @Transactional
    public LibraryChangesResponse apply(UUID userId, List<LibraryChange> changes)
    {
        if (changes == null || changes.isEmpty() || changes.size() > MAX_CHANGES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SIZE",
                    "Send between 1 and " + MAX_CHANGES + " changes");
        }

        // First statement on purpose: it locks the user's row (see LibraryRepository.BUMP_SQL).
        long version = repository.bumpVersion(userId).orElseThrow(LibraryService::userNotFound);

        List<RejectedChange> rejected = new ArrayList<>();
        for (int i = 0; i < changes.size(); i++) {
            LibraryChange change = changes.get(i);
            String reason = applyOne(userId, change);
            if (reason != null) {
                rejected.add(change == null
                        ? new RejectedChange(i, null, null, null, null, reason)
                        : new RejectedChange(i, change.kind(), change.op(), change.source(), change.sourceId(), reason));
            }
        }
        return new LibraryChangesResponse(version, rejected);
    }

    // null = written, or nothing to do (adding twice / removing a missing row). Otherwise the reason it was skipped.
    private String applyOne(UUID userId, LibraryChange change)
    {
        if (change == null || change.kind() == null || change.op() == null
                || change.source() == null || change.sourceId() == null) {
            return "INVALID_CHANGE";
        }
        boolean favorite = FAVORITE.equals(change.kind());
        if (!favorite && !SHARE.equals(change.kind())) {
            return "UNKNOWN_KIND";
        }
        boolean add = ADD.equals(change.op());
        if (!add && !REMOVE.equals(change.op())) {
            return "UNKNOWN_OP";
        }
        if (!favorite && !add) {
            return "SHARE_REMOVE_NOT_ALLOWED"; // shares are append-only
        }

        Optional<ArtworkRef> artwork = repository.findArtwork(change.source(), change.sourceId());

        if(add)
        {
            if (artwork.isEmpty() || !artwork.get().accepted()) {
                return "ARTWORK_NOT_FOUND";
            }
            if (favorite) {
                repository.addFavorite(userId, artwork.get().id());
            } else {
                repository.addShare(userId, artwork.get().id());
            }
        }
        else if(artwork.isPresent())
        {
            repository.removeFavorite(userId, artwork.get().id());
        }
        return null;
    }

    // A work with no section gets "featured", the app's id for "only under All".
    private static List<LibraryEntry> entries(List<LibraryRow> rows)
    {
        List<LibraryEntry> entries = new ArrayList<>();
        for(LibraryRow row: rows)
        {
            ArtworkItem artwork = row.artwork();

            Optional<Section> section = Section.ofDepartment(
                    artwork.source(),
                    artwork.department()
            );

            String sectionId = ListKeys.FEATURED;
            if(section.isPresent())
            {
                sectionId = section.get().getId();
            }

            LibraryEntry entry = new LibraryEntry(
                    artwork,
                    sectionId,
                    row.at()
            );

            entries.add(entry);
        }
        return List.copyOf(entries);
    }
    private static ApiException userNotFound() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "User no longer exists");
    }
}
