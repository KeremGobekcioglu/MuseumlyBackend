package com.kg.museumly.backend.parser;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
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
import java.util.List;

// One-off import of Cleveland's open-access data.json (a plain top-level array).
@Component
public class ClevelandJsonImportRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ClevelandJsonImportRunner.class);
    private static final int BATCH_SIZE = 1000;

    private final boolean enabled;
    private final String jsonPath;
    private final ClevelandArtworkWriter clevelandArtworkWriter;
    // Jackson 3 turns FAIL_ON_TRAILING_TOKENS on by default; we stream records, so the next one always "trails".
    private final JsonMapper jsonMapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    public ClevelandJsonImportRunner(
            @Value("${museumly.import.cleveland.enabled:false}") boolean enabled,
            @Value("${museumly.import.cleveland.json-path:}") String jsonPath,
            ClevelandArtworkWriter clevelandArtworkWriter
    ) {
        this.enabled = enabled;
        this.jsonPath = jsonPath;
        this.clevelandArtworkWriter = clevelandArtworkWriter;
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

                ClevelandJsonRow row = ClevelandJsonMapper.toRow(record);
                if (row == null) {
                    continue;
                }
                kept = kept + 1;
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

        log.info("Cleveland JSON import: {} records read, {} kept", total, kept);
    }
}