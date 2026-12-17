package com.kg.museumly.backend.imagesize;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.*;

class MetImageSizeWorkerTest {
    private final MetImageSizePicker picker = mock(MetImageSizePicker.class);
    private final ImageHeaderReader reader = mock(ImageHeaderReader.class);
    private final MetImageSizeWriter writer = mock(MetImageSizeWriter.class);
    private final MetImageSizeWorker worker = new MetImageSizeWorker("pilot", 40, 20, 0, picker, reader, writer);

    @BeforeEach
    void setUp() {
        when(picker.pickNext(0, "pilot", 40, 20))
                .thenReturn(List.of(new MetImageSizePicker.Candidate(7, "100", "small")));
    }

    @Test
    void rejectsInvalidScopeAtConstruction() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new MetImageSizeWorker("pilt", 40, 20, 0, picker, reader, writer))
                .withMessageContainingAll("museumly.image-size.met.scope", "pilot", "all", "pilt");
    }

    @Test
    void blockPausesAndRetriesSameRowAfterCooldown() {
        when(reader.read("small")).thenReturn(ImageSizeResult.blocked("status 429"),
                ImageSizeResult.measured(45, 72));
        worker.tick();
        worker.tick();
        verify(reader).read("small");
        verifyNoInteractions(writer);

        ReflectionTestUtils.setField(worker, "pausedUntil", Instant.EPOCH);
        worker.tick();
        verify(reader, times(2)).read("small");
        verify(writer).save(7, 45, 72);
    }

    @Test
    void failureRetriesOnceThenAdvances() {
        when(reader.read("small")).thenReturn(ImageSizeResult.failed("status 404"));
        worker.tick();
        worker.tick();
        verify(reader, times(2)).read("small");
        verify(picker).pickNext(7, "pilot", 40, 20);
        verifyNoInteractions(writer);
    }

    @Test
    void measuredDimensionsAreSaved() {
        when(reader.read("small")).thenReturn(ImageSizeResult.measured(800, 509));
        worker.tick();
        verify(writer).save(7, 800, 509);
    }
}
