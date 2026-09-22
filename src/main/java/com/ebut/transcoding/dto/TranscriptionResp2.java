package com.ebut.transcoding.dto;

import org.springframework.http.HttpStatusCode;

public record TranscriptionResp2(
        int statusCode,
        String message,
        Boolean error,
        TranscriptionResponse transcriptionResponse
) {
}

