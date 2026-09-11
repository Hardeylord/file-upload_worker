package com.ebut.transcoding.model;

import java.nio.file.Path;
import java.util.List;

public record TranscodeOutput(
        List<String> resolution,
        double duration,
        Path output,
        Path audioFile
) {
}
