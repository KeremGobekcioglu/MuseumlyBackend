package com.kg.museumly.backend.imagesize;

import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class ImageHeaderReaderTest {
    private final ImageHeaderReader reader = new ImageHeaderReader(RestClient.builder());

    private ImageSizeResult measure(String name) throws IOException {
        try (var body = getClass().getResourceAsStream("/imagesize/" + name)) {
            return reader.measure(body);
        }
    }

    @Test
    void plainJpegKeepsDimensions() throws IOException {
        assertThat(measure("plain.jpg")).isEqualTo(ImageSizeResult.measured(32, 19));
    }

    @Test
    void orientationSixSwapsDimensions() throws IOException {
        assertThat(measure("six.jpg")).isEqualTo(
                new ImageSizeResult(ImageSizeOutcome.MEASURED, 19, 32, null, true));
    }

    @Test
    void pngIsRejected() throws IOException {
        assertThat(measure("plain.png")).isEqualTo(ImageSizeResult.failed("not a JPEG"));
    }
}
