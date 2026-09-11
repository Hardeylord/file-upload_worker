package com.ebut.transcoding.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TranscriptionResponse(
        List<Candidate> candidates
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
