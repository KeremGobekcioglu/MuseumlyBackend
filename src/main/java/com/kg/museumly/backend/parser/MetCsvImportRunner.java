package com.kg.museumly.backend.parser;

import com.kg.museumly.backend.fame.FameEntry;
import com.kg.museumly.backend.fame.FameFile;
import com.kg.museumly.backend.section.Department;
import com.kg.museumly.backend.section.Museum;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;


@Component
@Order(1)
public class MetCsvImportRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MetCsvImportRunner.class);

    private static final Set<String> DEPARTMENTS = Department.csvNames(Museum.MET);

    private final boolean enabled;
    private final String csvPath;
    private final MetArtworkWriter metArtworkWriter;
    private static final int BATCH_SIZE = 1000;

    private final String famePath;
    public MetCsvImportRunner(
            @Value("${museumly.import.met.enabled:false}") boolean enabled,
            @Value("${museumly.import.met.csv-path:}") String csvPath,
            MetArtworkWriter metArtworkWriter,
            @Value("${museumly.fame.met-path:}") String famePath
    ) {
        this.enabled = enabled;
        this.csvPath = csvPath;
        this.metArtworkWriter = metArtworkWriter;
        this.famePath = famePath;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (!enabled) {
            return;
        }

        Path csv = Path.of(csvPath);
        if (!Files.isReadable(csv)) {
            log.warn("Met CSV import enabled but file not readable at {}, skipping import", csv.toAbsolutePath());
            return;
        }
        Map<String, FameEntry> fame = loadFame();
        int famousOutside = 0;
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .build();

        int total = 0;
        int kept = 0;
        List<MetCsvRow> batch = new ArrayList<>();
        try (BufferedReader reader = openSkippingBom(csv);
             CSVParser parser = format.parse(reader)) {

            for (CSVRecord record : parser) {
                total = total + 1;

                String publicDomain = record.get("Is Public Domain");
                if (!"True".equals(publicDomain)) {
                    continue;
                }

                String department = record.get("Department");
                if (!DEPARTMENTS.contains(department)) {
                    // Outside every section: only famous works are imported,
                    // and they appear only in `featured` (featured-and-fame-decisions §7).
                    String objectId = record.get("Object ID").strip();
                    if (!FameFile.isFamous(fame.get(objectId))) {
                        continue;
                    }
                    famousOutside = famousOutside + 1;
                }

                kept = kept + 1;

                MetCsvRow row = MetCsvMapper.toRow(record);
                batch.add(row);
                if(batch.size() == BATCH_SIZE)
                {
                    metArtworkWriter.upsertBatch(batch);
                    batch.clear();
                }
            }
            if(!batch.isEmpty())
            {
                metArtworkWriter.upsertBatch(batch);
            }
        }

        log.info("Met CSV import: {} rows read, {} upserted ({} famous from outside the sections)",
                total, kept, famousOutside);
    }

    // Without a fame file the import still works, but no outside-section works
    // are imported. That is a warning, not an error.
    private Map<String, FameEntry> loadFame() throws IOException
    {
        if (famePath.isBlank()) {
            log.warn("museumly.fame.met-path not set: importing section departments only");
            return new HashMap<>();
        }
        Path path = Path.of(famePath);
        if (!Files.isReadable(path)) {
            log.warn("Met fame file not readable at {}: importing section departments only",
                    path.toAbsolutePath());
            return new HashMap<>();
        }
        Map<String, FameEntry> fame = FameFile.read(path, "met_object_id");
        log.info("Met fame file: {} entries", fame.size());
        return fame;
    }

    // The Met CSV starts with a UTF-8 BOM. Commons CSV would read it as part
    // of the first header name ("\uFEFFObject Number"), so skip it if present.
    private static BufferedReader openSkippingBom(Path csv) throws IOException {
        BufferedReader reader = Files.newBufferedReader(csv, StandardCharsets.UTF_8);
        try {
            reader.mark(1);
            int first = reader.read();
            if (first != '\uFEFF') {
                reader.reset();
            }
            return reader;
        } catch (IOException e) {
            reader.close();
            throw e;
        }
    }
}