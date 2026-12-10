package com.kg.museumly.backend.placement;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

// Runs after the museum imports (1, 2) and the fame import (3), so rows and fame data are current.
@Component
@Order(4)
public class PlacementBuildRunner implements ApplicationRunner {

    private final boolean enabled;
    private final PlacementBuilder builder;

    public PlacementBuildRunner(
            @Value("${museumly.build.placements.enabled:false}") boolean enabled,
            PlacementBuilder builder
    ) {
        this.enabled = enabled;
        this.builder = builder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        builder.build();
    }
}