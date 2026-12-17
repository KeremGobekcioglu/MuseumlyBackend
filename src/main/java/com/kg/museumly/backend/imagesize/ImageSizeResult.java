package com.kg.museumly.backend.imagesize;

public record ImageSizeResult(ImageSizeOutcome outcome, Integer width, Integer height, String error,
                              boolean exifSwap) {
    public ImageSizeResult(ImageSizeOutcome outcome, Integer width, Integer height, String error) {
        this(outcome, width, height, error, false);
    }

    public static ImageSizeResult measured(int width, int height) {
        return new ImageSizeResult(ImageSizeOutcome.MEASURED, width, height, null);
    }

    public static ImageSizeResult blocked(String error) {
        return new ImageSizeResult(ImageSizeOutcome.BLOCKED, null, null, error);
    }

    public static ImageSizeResult failed(String error) {
        return new ImageSizeResult(ImageSizeOutcome.FAILED, null, null, error);
    }
}
