package com.ebut.transcoding.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

@Data
@AllArgsConstructor
public class TranscodeJob {
    private String jobId;
    private String type;
    private String videoId;
    private String input;
}
