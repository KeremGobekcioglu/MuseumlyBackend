package com.kg.museumly.backend.fame;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

// Runs after the museum imports (Met = 1, Cleveland = 2), so new rows exist.
@Component
@Order(3)
public class FameImportRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(FameImportRunner.class);

    private final boolean enabled;
    private final String metPath;
    private final String clevelandPath;
    private final FameWriter fameWriter;

    public FameImportRunner(
            @Value("${museumly.import.fame.enabled:false}") boolean enabled,
            @Value("${museumly.fame.met-path:}") String metPath,
            @Value("${museumly.fame.cleveland-path:}") String clevelandPath,
            FameWriter fameWriter
    ) {
        this.enabled = enabled;
        this.metPath = metPath;
        this.clevelandPath = clevelandPath;
        this.fameWriter = fameWriter;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException  {
        if(!enabled)
        {
            return;
        }
        Path met = readablePath(metPath, "Met");
        if(met != null)
        {
            Map<String, FameEntry> entries = FameFile.read(met, "met_object_id");
            if (entries.isEmpty()) {
                // A half-written file must not wipe the fame columns.
                log.warn("Met fame file {} has no entries, leaving fame columns as they are", met);
            }
            else {
                int updated = fameWriter.replaceMet(entries);
                log.info("Met fame import: {} entries in file, {} rows updated", entries.size(), updated);
            }
        }
        Path cleveland = readablePath(clevelandPath, "Cleveland");
        if(cleveland != null)
        {
            Map<String, FameEntry> entries = FameFile.read(cleveland, "accession_number");
            if (entries.isEmpty()) {
                // A half-written file must not wipe the fame columns.
                log.warn("Cleveland fame file {} has no entries, leaving fame columns as they are", cleveland);
            }
            else {
                int updated = fameWriter.replaceCleveland(entries);
                log.info("Cleveland fame import: {} entries in file, {} rows updated", entries.size(), updated);
            }
        }
    }

    // A missing file skips that museum and leaves its fame columns untouched:
    // clearing only happens inside replaceMet / replaceCleveland.
    private Path readablePath(String value, String museum) {
        if (value.isBlank()) {
            log.warn("{} fame path not set, skipping", museum);
            return null;
        }
        Path path = Path.of(value);
        if (!Files.isReadable(path)) {
            log.warn("{} fame file not readable at {}, skipping", museum, path.toAbsolutePath());
            return null;
        }
        return path;
    }
}
