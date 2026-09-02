package com.ebut.transcoding.model;


public record VideoVariant(
        String label,
        int width,
        int height,
        String bitrate
) {
}
