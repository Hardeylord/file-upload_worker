package com.ebut.transcoding.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.annotation.Nullable;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TranscriptionResponse(
        @Nullable
        List<Candidate> candidates,
        Boolean error,
        String message
) {
    public record Candidate(
            Content content
    ) {}

    public record Content(
            List<Part> parts
    ) {}

    public record Part(
            String text,
            @JsonProperty("audioTranscription") AudioTranscription audioTranscription
    ) {}

    public record AudioTranscription(
            String text,
            List<WordInfo> words
    ) {}

    public record WordInfo(
            String word,
            String startOffset,
            String endOffset
    ) {}
}
