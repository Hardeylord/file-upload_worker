package com.ebut.transcoding.model;


public record VideoInfo(
        int width,
        int height,
        double frameRate,
        double duration,
        long bitrate,
        String videoCodec,
        String audioCodec,
        Integer audioChannels,
        Integer audioSampleRate
) {
}
