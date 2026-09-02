package com.ebut.transcoding.model;

import java.nio.file.Path;
import java.util.List;

public record TranscodeOutput(
        List<String> resolution,
        Long fileSize,
        double duration,
        Path output
) {
}
