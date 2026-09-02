package com.ebut.transcoding.consumerService;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public class HlsTranscodingService {

    private final ObjectMapper mapper = new ObjectMapper();

    public record Variant(String resolution, String bitrate, String label, String profile, String level) {}

    public Path transcode(Path inputFile, Path outputRootDir) throws IOException, InterruptedException {

        if (!Files.exists(inputFile)) {
            throw new IllegalArgumentException("Input file does not exist: " + inputFile);
        }

        checkDependency("ffmpeg");
        checkDependency("ffprobe");

        String baseName = stripExtension(inputFile.getFileName().toString());
        Path outputPath = outputRootDir.resolve(baseName);

        if (Files.exists(outputPath)) {
            deleteRecursively(outputPath);
        }
        Files.createDirectories(outputPath);

        // ─── Probe source video ───────────────────────────────
        int width  = Integer.parseInt(probe(inputFile, "stream=width", "v:0"));
        int height = Integer.parseInt(probe(inputFile, "stream=height", "v:0"));
        String frameRateRaw = probeRaw(inputFile, "stream=avg_frame_rate", "v:0");
        String durationRaw  = probe(inputFile, "stream=duration", "v:0");
        String bitRateRaw   = probe(inputFile, "format=bit_rate", null);
        String codec        = probe(inputFile, "stream=codec_name", "v:0");
        String audioCodec   = probe(inputFile, "stream=codec_name", "a:0");
        String audioChannels    = probe(inputFile, "stream=channels", "a:0");
        String audioSampleRate  = probe(inputFile, "stream=sample_rate", "a:0");

        long fileSizeBytes = Files.size(inputFile);

        double frameRateExact = parseFrameRate(frameRateRaw);
        int frameRate = (int) Math.floor(frameRateExact);
        double durationSeconds = Double.parseDouble(durationRaw);
        int gopSize = frameRate * 4;

        System.out.printf("Input resolution : %dx%d%n", width, height);
        System.out.printf("Frame rate       : %d fps%n", frameRate);
        System.out.printf("Duration         : %.3fs%n", durationSeconds);
        System.out.printf("GOP size         : %d frames%n", gopSize);

        // ─── Build quality ladder ───────────────────────────────
        List<Variant> variants = buildLadder(height);
        System.out.println("Quality ladder   : " + variants.stream().map(Variant::label).reduce((a, b) -> a + " -> " + b).orElse(""));

        // ─── Generate each HLS variant ───────────────────────────
        for (Variant v : variants) {
            System.out.println("Generating " + v.label() + "...");
            runFfmpegVariant(inputFile, outputPath, v, gopSize);
        }

        // ─── Master playlist ───────────────────────────────
        writeMasterPlaylist(outputPath, variants);

        // ─── metadata.json ───────────────────────────────
        writeMetadata(outputPath, baseName, inputFile.getFileName().toString(), fileSizeBytes,
                codec, width, height, frameRateExact, frameRate, gopSize, bitRateRaw,
                durationSeconds, audioCodec, audioChannels, audioSampleRate, variants);

        System.out.println("HLS generation completed: " + outputPath);
        return outputPath;
    }

    // ─── Quality ladder logic (mirrors the PS1 if/elseif chain) ───────────────
    private List<Variant> buildLadder(int height) {
        List<Variant> list = new ArrayList<>();
        if (height >= 1080) {
            list.add(new Variant("1920x1080", "5000k", "1080p", "high", "4.2"));
            list.add(new Variant("1280x720",  "2800k", "720p",  "main", "3.1"));
            list.add(new Variant("854x480",   "1400k", "480p",  "main", "3.1"));
        } else if (height >= 720) {
            list.add(new Variant("1280x720",  "2800k", "720p",  "main", "3.1"));
            list.add(new Variant("854x480",   "1400k", "480p",  "main", "3.1"));
        } else if (height >= 480) {
            list.add(new Variant("854x480",   "1400k", "480p",  "main", "3.1"));
            list.add(new Variant("640x360",   "800k",  "360p",  "main", "3.1"));
        } else {
            list.add(new Variant("640x360",   "800k",  "360p",  "main", "3.1"));
        }
        return list;
    }

    // ─── Run ffmpeg for one rendition ───────────────────────────
    private void runFfmpegVariant(Path inputFile, Path outputPath, Variant v, int gopSize)
            throws IOException, InterruptedException {

        Path segmentPath  = outputPath.resolve(v.label() + "_%03d.ts");
        Path playlistPath = outputPath.resolve(v.label() + ".m3u8");

        List<String> cmd = new ArrayList<>(List.of(
                "ffmpeg", "-y",
                "-i", inputFile.toString(),
                "-map", "0:v:0",
                "-map", "0:a?",
                "-c:v", "libx264",
                "-preset", "veryfast",
                "-profile:v", v.profile(),
                "-level:v", v.level(),
                "-b:v", v.bitrate(),
                "-s", v.resolution(),
                "-c:a", "aac",
                "-b:a", "128k",
                "-ac", "2",
                "-g", String.valueOf(gopSize),
                "-keyint_min", String.valueOf(gopSize),
                "-sc_threshold", "0",
                // IMPORTANT: this must stay ONE argument, not split on spaces
                "-force_key_frames", "expr:gte(t,n_forced*4)",
                "-hls_time", "4",
                "-hls_list_size", "0",
                "-hls_flags", "independent_segments",
                "-hls_segment_filename", segmentPath.toString(),
                playlistPath.toString()
        ));

        int exitCode = runProcess(cmd);
        if (exitCode != 0) {
            throw new RuntimeException("ffmpeg failed generating " + v.label() + " (exit code " + exitCode + ")");
        }
    }

    // ─── Master playlist ───────────────────────────────
    private void writeMasterPlaylist(Path outputPath, List<Variant> variants) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("#EXTM3U\n#EXT-X-VERSION:3\n");

        for (Variant v : variants) {
            int bandwidthK = Integer.parseInt(v.bitrate().replace("k", ""));
            int bandwidth = bandwidthK * 1000 + 128000;
            sb.append("\n#EXT-X-STREAM-INF:BANDWIDTH=").append(bandwidth)
                    .append(",RESOLUTION=").append(v.resolution())
                    .append(",CODECS=\"avc1.640028,mp4a.40.2\"\n");
            sb.append(v.label()).append(".m3u8\n");
        }

        Files.writeString(outputPath.resolve("master.m3u8"), sb.toString(), StandardCharsets.UTF_8);
    }

    // ─── metadata.json ───────────────────────────────
    private void writeMetadata(Path outputPath, String baseName, String originalName, long fileSizeBytes,
                               String codec, int width, int height, double frameRateExact, int frameRate,
                               int gopSize, String bitRateRaw, double durationSeconds,
                               String audioCodec, String audioChannels, String audioSampleRate,
                               List<Variant> variants) throws IOException {

        ObjectNode root = mapper.createObjectNode();

        ObjectNode file = root.putObject("file");
        file.put("name", baseName);
        file.put("originalName", originalName);
        file.put("sizeBytes", fileSizeBytes);
        file.put("sizeMB", Math.round((fileSizeBytes / 1048576.0) * 100.0) / 100.0);

        ObjectNode video = root.putObject("video");
        video.put("codec", codec);
        video.put("width", width);
        video.put("height", height);
        video.put("frameRate", frameRateExact);
        video.put("frameRateInt", frameRate);
        video.put("gopSize", gopSize);
        video.put("bitRateBps", bitRateRaw != null && !bitRateRaw.isBlank() ? Long.parseLong(bitRateRaw) : null);
        video.put("durationSeconds", durationSeconds);
        video.put("durationFormatted", formatDuration(durationSeconds));

        ObjectNode audio = root.putObject("audio");
        audio.put("codec", audioCodec);
        audio.put("channels", audioChannels != null && !audioChannels.isBlank() ? Integer.parseInt(audioChannels) : null);
        audio.put("sampleRateHz", audioSampleRate != null && !audioSampleRate.isBlank() ? Integer.parseInt(audioSampleRate) : null);

        ObjectNode hls = root.putObject("hls");
        hls.put("masterPlaylist", "master.m3u8");
        hls.put("segmentSeconds", 4);
        ArrayNode variantsArr = hls.putArray("variants");
        for (Variant v : variants) {
            String[] wh = v.resolution().split("x");
            int bandwidthK = Integer.parseInt(v.bitrate().replace("k", ""));
            ObjectNode vn = variantsArr.addObject();
            vn.put("label", v.label());
            vn.put("resolution", v.resolution());
            vn.put("width", Integer.parseInt(wh[0]));
            vn.put("height", Integer.parseInt(wh[1]));
            vn.put("videoBitrate", v.bitrate());
            vn.put("audioBitrate", "128k");
            vn.put("totalBandwidth", bandwidthK * 1000 + 128000);
            vn.put("playlist", v.label() + ".m3u8");
        }

        root.put("generatedAt", DateTimeFormatter.ISO_INSTANT.format(Instant.now()));

        mapper.writerWithDefaultPrettyPrinter().writeValue(outputPath.resolve("metadata.json").toFile(), root);
    }

    // ─── ffprobe helpers ───────────────────────────────
    private String probe(Path inputFile, String showEntries, String streamSelector) throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>(List.of("ffprobe", "-v", "error"));
        if (streamSelector != null) {
            cmd.add("-select_streams");
            cmd.add(streamSelector);
        }
        cmd.add("-show_entries");
        cmd.add(showEntries);
        cmd.add("-of");
        cmd.add("csv=p=0");
        cmd.add(inputFile.toString());
        return runProcessCaptureOutput(cmd).trim();
    }

    private String probeRaw(Path inputFile, String showEntries, String streamSelector) throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>(List.of(
                "ffprobe", "-v", "0",
                "-of", "default=noprint_wrappers=1:nokey=1",
                "-select_streams", streamSelector,
                "-show_entries", showEntries,
                inputFile.toString()
        ));
        return runProcessCaptureOutput(cmd).trim();
    }

    private double parseFrameRate(String raw) {
        if (raw.matches("^\\d+/\\d+$")) {
            String[] parts = raw.split("/");
            double num = Double.parseDouble(parts[0]);
            double denom = Double.parseDouble(parts[1]);
            if (denom == 0) denom = 1;
            return num / denom;
        }
        return Double.parseDouble(raw);
    }

    private String formatDuration(double seconds) {
        Duration d = Duration.ofMillis((long) (seconds * 1000));
        long h = d.toHours();
        long m = d.toMinutesPart();
        long s = d.toSecondsPart();
        long ms = d.toMillisPart();
        return String.format("%02d:%02d:%02d.%03d", h, m, s, ms);
    }

    // ─── Process execution ───────────────────────────────
    private void checkDependency(String cmdName) throws IOException, InterruptedException {
        try {
            runProcessCaptureOutput(List.of(cmdName, "-version"));
        } catch (IOException e) {
            throw new IllegalStateException("'" + cmdName + "' is not installed or not on PATH.", e);
        }
    }

    private int runProcess(List<String> command) throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);
        Process process = pb.start();

        // Drain output so the process doesn't block on a full buffer
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                System.out.println("[ffmpeg] " + line);
            }
        }

        return process.waitFor();
    }

    private String runProcessCaptureOutput(List<String> command) throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(false); // keep stdout clean for parsing
        Process process = pb.start();

        String output;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            output = reader.lines().reduce("", (a, b) -> a + b + "\n");
        }

        int exit = process.waitFor();
        if (exit != 0) {
            throw new IOException(String.join(" ", command) + " exited with code " + exit);
        }
        return output;
    }

    private String stripExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    private void deleteRecursively(Path path) throws IOException {
        try (var walk = Files.walk(path)) {
            walk.sorted((a, b) -> b.compareTo(a)) // delete children before parents
                    .forEach(p -> {
                        try { Files.delete(p); } catch (IOException ignored) {}
                    });
        }
    }
}