package com.kg.museumly.backend.parser;

import com.kg.museumly.backend.fame.FameEntry;
import com.kg.museumly.backend.fame.FameFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// One-off import of Cleveland's open-access data.json (a plain top-level array).
// Order 2: after Met, before the fame importer (3).
@Component
@Order(2)
public class ClevelandJsonImportRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ClevelandJsonImportRunner.class);
    private static final int BATCH_SIZE = 1000;

    private final boolean enabled;
    private final String jsonPath;
    private final ClevelandArtworkWriter clevelandArtworkWriter;
    private final String famePath;
    // Jackson 3 turns FAIL_ON_TRAILING_TOKENS on by default; we stream records, so the next one always "trails".
    private final JsonMapper jsonMapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    public ClevelandJsonImportRunner(
            @Value("${museumly.import.cleveland.enabled:false}") boolean enabled,
            @Value("${museumly.import.cleveland.json-path:}") String jsonPath,
            ClevelandArtworkWriter clevelandArtworkWriter,
            @Value("${museumly.fame.cleveland-path:}") String famePath
    ) {
        this.enabled = enabled;
        this.jsonPath = jsonPath;
        this.clevelandArtworkWriter = clevelandArtworkWriter;
        this.famePath = famePath;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (!enabled) {
            return;
        }

        Path json = Path.of(jsonPath);
        if (!Files.isReadable(json)) {
            log.warn("Cleveland import enabled but file not readable at {}, skipping import", json.toAbsolutePath());
            return;
        }

        Map<String, FameEntry> fame = loadFame();
        int famousOutside = 0;

        int total = 0;
        int kept = 0;
        List<ClevelandJsonRow> batch = new ArrayList<>();
        try (InputStream in = Files.newInputStream(json);
             JsonParser parser = jsonMapper.createParser(in)) {

            if (parser.nextToken() != JsonToken.START_ARRAY) {
                throw new IllegalStateException("Expected a JSON array at the top of " + json);
            }

            // readTree builds only the current record and stops on its END_OBJECT.
            while (parser.nextToken() == JsonToken.START_OBJECT) {
                JsonNode record = jsonMapper.readTree(parser);
                total = total + 1;

                ClevelandJsonRow row = ClevelandJsonMapper.toRow(record, fame);
                if (row == null) {
                    continue;
                }
                kept = kept + 1;
                if (!ClevelandJsonMapper.inSection(row.department())) {
                    famousOutside = famousOutside + 1;
                }
                batch.add(row);
                if (batch.size() == BATCH_SIZE) {
                    clevelandArtworkWriter.upsertBatch(batch);
                    batch.clear();
                }
            }
            if (!batch.isEmpty()) {
                clevelandArtworkWriter.upsertBatch(batch);
            }
        }

        log.info("Cleveland JSON import: {} records read, {} kept ({} famous from outside the sections)",
                total, kept, famousOutside);
    }

    // Same rule as the Met runner: no fame file is a warning, and then only
    // section departments are imported.
    private Map<String, FameEntry> loadFame() throws IOException {
        if (famePath.isBlank()) {
            log.warn("museumly.fame.cleveland-path not set: importing section departments only");
            return new HashMap<>();
        }
        Path path = Path.of(famePath);
        if (!Files.isReadable(path)) {
            log.warn("Cleveland fame file not readable at {}: importing section departments only",
                    path.toAbsolutePath());
            return new HashMap<>();
        }
        Map<String, FameEntry> fame = FameFile.read(path, "accession_number");
        log.info("Cleveland fame file: {} entries", fame.size());
        return fame;
    }
}