package com.ebut.transcoding.consumerService.transcoding;

import com.ebut.transcoding.model.VideoInfo;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;

@Service
public class FFprobeService {

    private final ObjectMapper objectMapper;

    public FFprobeService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public VideoInfo probe(Path input) throws IOException, InterruptedException {

        ProcessBuilder processBuilder = new ProcessBuilder(
                "ffprobe",
                "-v", "quiet",
                "-print_format", "json",
                "-show_format",
                "-show_streams",
                input.toString()
        );

        processBuilder.redirectErrorStream(true);

        Process process = processBuilder.start();

        String output = new String(
                process.getInputStream().readAllBytes()
        );

        int exitCode = process.waitFor();

        if (exitCode != 0) {
            throw new RuntimeException(
                    "ffprobe failed with exit code " + exitCode
            );
        }

        return parse(output);
    }

    private VideoInfo parse(String json) throws IOException {

        JsonNode root = objectMapper.readTree(json);

        JsonNode video = null;
        JsonNode audio = null;

        for (JsonNode stream : root.get("streams")) {

            String codecType = stream
                    .path("codec_type")
                    .asText();

            if ("video".equals(codecType) && video == null) {
                video = stream;
            }

            if ("audio".equals(codecType) && audio == null) {
                audio = stream;
            }
        }

        JsonNode format = root.path("format");

        int width = video.path("width").asInt();
        int height = video.path("height").asInt();

        double frameRate = parseFrameRate(
                video.path("avg_frame_rate").asText()
        );

        double duration = video.has("duration")
                ? video.path("duration").asDouble()
                : format.path("duration").asDouble();

        long bitrate = format.path("bit_rate").asLong(0);

        String videoCodec =
                video.path("codec_name").asText();

        String audioCodec = audio != null
                ? audio.path("codec_name").asText()
                : null;

        Integer audioChannels = audio != null
                ? audio.path("channels").asInt()
                : null;

        Integer audioSampleRate = audio != null
                ? audio.path("sample_rate").asInt()
                : null;

        return new VideoInfo(
                width,
                height,
                frameRate,
                duration,
                bitrate,
                videoCodec,
                audioCodec,
                audioChannels,
                audioSampleRate
        );
    }

    private double parseFrameRate(String value) {

        if (value == null || value.isBlank()) {
            return 0;
        }

        if (value.contains("/")) {

            String[] parts = value.split("/");

            double numerator =
                    Double.parseDouble(parts[0]);

            double denominator =
                    Double.parseDouble(parts[1]);

            if (denominator == 0) {
                return 0;
            }

            return numerator / denominator;
        }

        return Double.parseDouble(value);
    }
}
