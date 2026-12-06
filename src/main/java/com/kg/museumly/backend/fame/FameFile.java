package com.kg.museumly.backend.fame;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

public final class FameFile {

    // The one place for the fame threshold (featured-and-fame-decisions §2, §3).
    // Raising it is always safe. Lowering it needs a museum re-import, because
    // outside-section works below the old threshold were never imported.
    public static final int MIN_SITELINKS = 3;

    // wow singleton pattern
    private FameFile() {
    }

    // Reads a fame CSV with the columns qid, <keyColumn>, sitelinks.
    // keyColumn is "met_object_id" for Met and "accession_number" for Cleveland.
    // If a key appears more than once, the row with the most sitelinks wins.
    public static Map<String, FameEntry> read(Path csv, String keyColumn) throws IOException
    {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .build();
        Map<String, FameEntry> entries = new HashMap<>();
        try(
                BufferedReader reader = Files.newBufferedReader(csv, StandardCharsets.UTF_8);
                CSVParser parser = format.parse(reader)
        ) {
            for(CSVRecord record : parser)
            {
                String key = record.get(keyColumn).strip();
                if (key.isEmpty()) {
                    continue;
                }
                String qid = record.get("qid").strip();
                int sitelinks = Integer.parseInt(record.get("sitelinks").strip());
                FameEntry existing = entries.get(key);
                if(existing == null || sitelinks > existing.sitelinks())
                {
                    entries.put(key, new FameEntry(qid, sitelinks));
                }
            }
        }
        return entries;
    }
    public static boolean isFamous(FameEntry entry) {
        if (entry == null) {
            return false;
        }
        return entry.sitelinks() >= MIN_SITELINKS;
    }
}
