package com.kg.museumly.backend.fame;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public class FameImportRunnerTest {

    @TempDir
    Path tempDir;

    @Test
    void headerOnlyFileDoesNotClearTheFameColumns() throws IOException {
        Path csv = tempDir.resolve("wikidata_met.csv");
        Files.writeString(csv, "qid,met_object_id,sitelinks\n");
        FameWriter writer = Mockito.mock(FameWriter.class);
        FameImportRunner runner = new FameImportRunner(true, csv.toString(), "", writer);

        runner.run(null);

        Mockito.verify(writer, Mockito.never()).replaceMet(Mockito.anyMap());
    }

    @Test
    void fileWithEntriesIsWritten() throws IOException {
        Path csv = tempDir.resolve("wikidata_met.csv");
        Files.writeString(csv, "qid,met_object_id,sitelinks\nQ1,100,5\n");
        FameWriter writer = Mockito.mock(FameWriter.class);
        FameImportRunner runner = new FameImportRunner(true, csv.toString(), "", writer);

        runner.run(null);

        Mockito.verify(writer, Mockito.times(1)).replaceMet(Mockito.anyMap());
    }

    @Test
    void disabledRunnerWritesNothing() throws IOException {
        Path csv = tempDir.resolve("wikidata_met.csv");
        Files.writeString(csv, "qid,met_object_id,sitelinks\nQ1,100,5\n");
        FameWriter writer = Mockito.mock(FameWriter.class);

        new FameImportRunner(false, csv.toString(), "", writer).run(null);

        Mockito.verifyNoInteractions(writer);
    }

    @Test
    void missingMetFileSkipsMetButStillImportsCleveland() throws IOException {
        Path cleveland = tempDir.resolve("wikidata_cleveland.csv");
        Files.writeString(cleveland, "qid,accession_number,sitelinks\nQ1,1916.1,5\n");
        FameWriter writer = Mockito.mock(FameWriter.class);

        new FameImportRunner(true, tempDir.resolve("nope.csv").toString(), cleveland.toString(), writer).run(null);

        Mockito.verify(writer, Mockito.never()).replaceMet(Mockito.anyMap());
        Mockito.verify(writer).replaceCleveland(Map.of("1916.1", new FameEntry("Q1", 5)));
    }

    @Test
    void headerOnlyClevelandFileDoesNotClearTheFameColumns() throws IOException {
        Path cleveland = tempDir.resolve("wikidata_cleveland.csv");
        Files.writeString(cleveland, "qid,accession_number,sitelinks\n");
        FameWriter writer = Mockito.mock(FameWriter.class);

        new FameImportRunner(true, "", cleveland.toString(), writer).run(null);

        Mockito.verifyNoInteractions(writer);
    }
}
