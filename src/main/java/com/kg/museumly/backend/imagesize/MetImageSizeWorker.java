package com.kg.museumly.backend.imagesize;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "museumly.image-size.met.enabled", havingValue = "true")
public class MetImageSizeWorker {
    private static final Logger log = LoggerFactory.getLogger(MetImageSizeWorker.class);
    private static final Duration IDLE_PAUSE = Duration.ofMinutes(1);
    private static final Duration FIRST_COOLDOWN = Duration.ofMinutes(1);
    private static final Duration MAX_COOLDOWN = Duration.ofMinutes(30);

    private final String scope;
    private final int pilotMaxPosition;
    private final int batchSize;
    private final long pacingMs;
    private final MetImageSizePicker picker;
    private final ImageHeaderReader reader;
    private final MetImageSizeWriter writer;

    private long lastId;
    private Instant pausedUntil = Instant.EPOCH;
    private Duration cooldown;
    private int measured;
    private int swaps;
    private int blocked;
    private final Map<String, Integer> failures = new LinkedHashMap<>();
    private boolean summarized;

    public MetImageSizeWorker(
            @Value("${museumly.image-size.met.scope}") String scope,
            @Value("${museumly.image-size.met.pilot-max-position}") int pilotMaxPosition,
            @Value("${museumly.image-size.met.batch-size}") int batchSize,
            @Value("${museumly.image-size.met.pacing-ms}") long pacingMs,
            MetImageSizePicker picker, ImageHeaderReader reader, MetImageSizeWriter writer) {
        if (!"pilot".equals(scope) && !"all".equals(scope)) {
            throw new IllegalArgumentException("museumly.image-size.met.scope must be 'pilot' or 'all', got '" + scope + "'");
        }
        this.scope = scope;
        this.pilotMaxPosition = pilotMaxPosition;
        this.batchSize = batchSize;
        this.pacingMs = pacingMs;
        this.picker = picker;
        this.reader = reader;
        this.writer = writer;
    }

    @Scheduled(fixedDelay = 1000)
    public void tick() {
        if (Instant.now().isBefore(pausedUntil)) {
            return;
        }
        var candidates = picker.pickNext(lastId, scope, pilotMaxPosition, batchSize);
        if (candidates.isEmpty()) {
            if (!summarized) {
                log.info("met-size idle measured={} failed={} exif swaps={} blocked={}",
                        measured, failures, swaps, blocked);
                summarized = true;
            }
            pausedUntil = Instant.now().plus(IDLE_PAUSE);
            return;
        }
        summarized = false;
        for (var candidate : candidates) {
            ImageSizeResult result = reader.read(candidate.url());
            if (result.outcome() == ImageSizeOutcome.FAILED) {
                if (!sleepPacing()) {
                    return;
                }
                result = reader.read(candidate.url());
            }
            switch (result.outcome()) {
                case BLOCKED -> {
                    startCooldown(candidate.sourceId(), result.error());
                    return;
                }
                case MEASURED -> {
                    writer.save(candidate.id(), result.width(), result.height());
                    measured++;
                    if (result.exifSwap()) {
                        swaps++;
                    }
                    log.info("met-size {} -> {}x{}{}", candidate.sourceId(), result.width(), result.height(),
                            result.exifSwap() ? " (exif swap)" : "");
                }
                case FAILED -> {
                    failures.merge(result.error(), 1, Integer::sum);
                    log.info("met-size {} -> FAILED: {}", candidate.sourceId(), result.error());
                }
            }
            cooldown = null;
            lastId = candidate.id();
            if (!sleepPacing()) {
                return;
            }
        }
    }

    private void startCooldown(String sourceId, String reason) {
        blocked++;
        cooldown = cooldown == null ? FIRST_COOLDOWN : cooldown.multipliedBy(2);
        if (cooldown.compareTo(MAX_COOLDOWN) > 0) {
            cooldown = MAX_COOLDOWN;
        }
        pausedUntil = Instant.now().plus(cooldown);
        log.warn("met-size {} blocked ({}), pausing {} min until {}",
                sourceId, reason, cooldown.toMinutes(), pausedUntil);
    }

    private boolean sleepPacing() {
        try {
            Thread.sleep(pacingMs);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
