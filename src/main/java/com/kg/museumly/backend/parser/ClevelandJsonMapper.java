package com.kg.museumly.backend.parser;

import com.kg.museumly.backend.fame.FameEntry;
import com.kg.museumly.backend.fame.FameFile;
import com.kg.museumly.backend.section.Department;
import com.kg.museumly.backend.section.Museum;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Maps one record of Cleveland's data.json to a row, or null if we don't import it.
public final class ClevelandJsonMapper {

    static final Set<String> DEPARTMENTS = Department.csvNames(Museum.CLEVELAND);

    private ClevelandJsonMapper() {
    }

    // Without a fame file: section departments only.
    public static ClevelandJsonRow toRow(JsonNode rec) {
        return toRow(rec, Map.of());
    }

    // fame: accession number -> entry. Outside the sections, only famous works
    // are kept (featured-and-fame-decisions §7).
    public static ClevelandJsonRow toRow(JsonNode rec, Map<String, FameEntry> fame) {
        if (!"CC0".equals(text(rec.path("share_license_status")))) {
            return null;
        }

        String department = text(rec.path("department"));
        String accession = text(rec.path("accession_number"));
        if (!inSection(department) && !isFamous(accession, fame)) {
            return null;
        }

        JsonNode web = rec.path("images").path("web");
        String webUrl = text(web.path("url"));
        if (webUrl == null) {
            return null;
        }

        JsonNode id = rec.path("id");
        if (!id.isIntegralNumber()) {
            return null;
        }
        String sourceId = String.valueOf(id.longValue());

        String title = text(rec.path("title"));
        if (title == null) {
            title = "Untitled";
        }

        // V6 CHECK: both sizes or neither.
        Integer width = positiveInt(web.path("width"));
        Integer height = positiveInt(web.path("height"));
        if (width == null || height == null) {
            width = null;
            height = null;
        }

        Artist artist = splitArtist(firstCreatorDescription(rec.path("creators")));
        String creationDate = text(rec.path("creation_date"));

        return new ClevelandJsonRow(
                sourceId,
                department,
                title,
                artist.name(),
                artist.bio(),
                creationDate,
                creationDate,
                intOrNull(rec.path("creation_date_earliest")),
                intOrNull(rec.path("creation_date_latest")),
                text(rec.path("type")),
                text(rec.path("technique")),
                text(rec.path("measurements")),
                text(rec.path("creditline")),
                joinCulture(rec.path("culture")),
                webUrl,
                text(rec.path("images").path("print").path("url")),
                width,
                height,
                text(rec.path("description")),
                text(rec.path("did_you_know")),
                accession,
                text(rec.path("current_location")),
                exhibitionCount(rec.path("exhibitions"))
        );
    }

    // exhibitions = {"current": [...], "legacy": [...]}; a missing list counts as 0.
    private static int exhibitionCount(JsonNode exhibitions) {
        return arraySize(exhibitions.path("current")) + arraySize(exhibitions.path("legacy"));
    }

    private static int arraySize(JsonNode node) {
        if (!node.isArray()) {
            return 0;
        }
        return node.size();
    }

    // Set.of(...).contains(null) throws, so check null first.
    static boolean inSection(String department) {
        return department != null && DEPARTMENTS.contains(department);
    }

    // Map.of().get(null) throws too.
    private static boolean isFamous(String accession, Map<String, FameEntry> fame) {
        return accession != null && FameFile.isFamous(fame.get(accession));
    }

    record Artist(String name, String bio) {
    }

    // "Camille Pissarro (French, 1830–1903)" -> name "Camille Pissarro", bio "French, 1830–1903"
    static Artist splitArtist(String description) {
        if (description == null) {
            return new Artist(null, null);
        }
        int open = description.indexOf('(');
        if (open < 0) {
            return new Artist(description.trim(), null);
        }
        String name = description.substring(0, open).trim();
        if (name.isEmpty()) {
            name = null;
        }
        String bio = null;
        int close = description.lastIndexOf(')');
        if (close > open) {
            bio = description.substring(open + 1, close);
        }
        return new Artist(name, bio);
    }

    private static String firstCreatorDescription(JsonNode creators) {
        for (int i = 0; i < creators.size(); i++) {
            String description = text(creators.get(i).path("description"));
            if (description != null) {
                return description;
            }
        }
        return null;
    }

    private static String joinCulture(JsonNode culture) {
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < culture.size(); i++) {
            String value = text(culture.get(i));
            if (value != null) {
                parts.add(value);
            }
        }
        if (parts.isEmpty()) {
            return null;
        }
        return String.join(", ", parts);
    }

    // Missing key, JSON null and blank string all become null.
    private static String text(JsonNode node) {
        if (!node.isString()) {
            return null;
        }
        String value = node.stringValue();
        if (value.isBlank()) {
            return null;
        }
        return value;
    }

    private static Integer intOrNull(JsonNode node) {
        if (!node.isInt()) {
            return null;
        }
        return node.intValue();
    }

    // Cleveland sends sizes as strings ("900").
    private static Integer positiveInt(JsonNode node) {
        String value = text(node);
        if (value == null) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(value);
            if (parsed <= 0) {
                return null;
            }
            return parsed;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}