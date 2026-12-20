package com.kg.museumly.backend.imagesize;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.Metadata;
import com.drew.metadata.MetadataException;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.jpeg.JpegDirectory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Duration;

@Component
public class ImageHeaderReader {
    private final RestClient client;

    public ImageHeaderReader(RestClient.Builder builder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(15));
        client = builder.requestFactory(factory)
                .defaultHeader(HttpHeaders.USER_AGENT, "Museumly/1.0 (+https://museumly.keremgobekcioglu.com)")
                .build();
    }

    public ImageSizeResult read(String url) {
        try {
            // Met file names can contain spaces; OkHttp in the app encodes them, URI.create refuses them.
// Safe because no Met URL contains '%' (checked 2026-12-20), so nothing is encoded twice.
            String encoded = url.replace(" ", "%20");
            URI uri = URI.create(encoded);
            if (uri.getHost() == null || !("https".equalsIgnoreCase(uri.getScheme())
                    || "http".equalsIgnoreCase(uri.getScheme()))) {
                return ImageSizeResult.failed("bad url");
            }
            return client.get().uri(uri).exchange((request, response) -> {
                int status = response.getStatusCode().value();
                if (status == 403 || status == 429) {
                    return ImageSizeResult.blocked("status " + status);
                }
                if (status != 200) {
                    return ImageSizeResult.failed("status " + status);
                }
                MediaType type = response.getHeaders().getContentType();
                if (type == null || !"image".equalsIgnoreCase(type.getType())) {
                    return ImageSizeResult.failed("not an image");
                }
                return measure(response.getBody());
            });
        } catch (IllegalArgumentException e) {
            return ImageSizeResult.failed("bad url");
        } catch (RestClientException e) {
            return ImageSizeResult.failed("network: " + e.getMessage());
        }
    }

    ImageSizeResult measure(InputStream body) {
        try {
            Metadata metadata = ImageMetadataReader.readMetadata(body);
            JpegDirectory jpeg = metadata.getFirstDirectoryOfType(JpegDirectory.class);
            if (jpeg == null) {
                return ImageSizeResult.failed("not a JPEG");
            }
            int width = jpeg.getImageWidth();
            int height = jpeg.getImageHeight();
            if (width <= 0 || height <= 0) {
                return ImageSizeResult.failed("invalid dimensions");
            }
            ExifIFD0Directory exif = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
            Integer orientation = exif == null ? null : exif.getInteger(ExifIFD0Directory.TAG_ORIENTATION);
            if (orientation != null && orientation >= 5 && orientation <= 8) {
                return new ImageSizeResult(ImageSizeOutcome.MEASURED, height, width, null, true);
            }
            return ImageSizeResult.measured(width, height);
        } catch (MetadataException | ImageProcessingException e) {
            return ImageSizeResult.failed("metadata: " + e.getMessage());
        } catch (IOException e) {
            return ImageSizeResult.failed("network: " + e.getMessage());
        }
    }
}
