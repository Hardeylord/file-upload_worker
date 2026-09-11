package com.ebut.transcoding.consumerService.transcoding;

import com.ebut.transcoding.model.VideoVariant;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
public class FFmpegService {

    public TranscodeOutput transcode(
            Path input,
            Path outputDirectory,
            List<VideoVariant> variants,
            int gopSize
    ) throws IOException, InterruptedException {

        Files.createDirectories(outputDirectory);

        Path audioFile = outputDirectory.resolve("audio.wav");

        List<String> command = new ArrayList<>();

        command.add("ffmpeg");
        command.add("-y");

        /*
         * ------------------------------------------------
         * INPUT
         * ------------------------------------------------
         */

        command.add("-i");
        command.add(input.toString());


        /*
         * ------------------------------------------------
         * FILTER
         * ------------------------------------------------
         */

        StringBuilder filter = new StringBuilder();

        filter.append("[0:v]split=")
                .append(variants.size());

        for (int i = 0; i < variants.size(); i++) {
            filter.append("[v")
                    .append(i)
                    .append("]");
        }

        filter.append(";");

        for (int i = 0; i < variants.size(); i++) {

            VideoVariant variant = variants.get(i);

            filter.append("[v")
                    .append(i)
                    .append("]")
                    .append("scale=")
                    .append(variant.width())
                    .append(":")
                    .append(variant.height())
                    .append("[v")
                    .append(i)
                    .append("out]");

            if (i < variants.size() - 1) {
                filter.append(";");
            }
        }

        command.add("-filter_complex");
        command.add(filter.toString());


        /*
         * ------------------------------------------------
         * MAP VIDEO + AUDIO FOR HLS
         * ------------------------------------------------
         */

        for (int i = 0; i < variants.size(); i++) {

            command.add("-map");
            command.add("[v" + i + "out]");

            command.add("-map");
            command.add("0:a?");
        }


        /*
         * ------------------------------------------------
         * VIDEO ENCODER
         * ------------------------------------------------
         */

        command.add("-c:v");
        command.add("libx264");

        command.add("-preset");
        command.add("veryfast");


        /*
         * ------------------------------------------------
         * VIDEO BITRATES
         * ------------------------------------------------
         */

        for (int i = 0; i < variants.size(); i++) {

            command.add("-b:v:" + i);
            command.add(variants.get(i).bitrate());
        }


        /*
         * ------------------------------------------------
         * GOP
         * ------------------------------------------------
         */

        command.add("-g");
        command.add(String.valueOf(gopSize));

        command.add("-keyint_min");
        command.add(String.valueOf(gopSize));

        command.add("-sc_threshold");
        command.add("0");

        command.add("-force_key_frames");
        command.add("expr:gte(t,n_forced*4)");


        /*
         * ------------------------------------------------
         * AUDIO FOR HLS
         * ------------------------------------------------
         */

        command.add("-c:a");
        command.add("aac");

        command.add("-b:a");
        command.add("128k");

        command.add("-ac");
        command.add("2");


        /*
         * ------------------------------------------------
         * HLS
         * ------------------------------------------------
         */

        command.add("-f");
        command.add("hls");

        /*
         * 10-second HLS segments
         */
        command.add("-hls_time");
        command.add("10");

        command.add("-hls_list_size");
        command.add("0");

        command.add("-hls_flags");
        command.add("independent_segments");


        /*
         * ------------------------------------------------
         * VARIANT MAP
         * ------------------------------------------------
         */

        StringBuilder variantMap = new StringBuilder();

        for (int i = 0; i < variants.size(); i++) {

            if (i > 0) {
                variantMap.append(" ");
            }

            variantMap
                    .append("v:")
                    .append(i)
                    .append(",a:")
                    .append(i)
                    .append(",name:")
                    .append(variants.get(i).label());
        }

        command.add("-var_stream_map");
        command.add(variantMap.toString());


        /*
         * ------------------------------------------------
         * MASTER PLAYLIST
         * ------------------------------------------------
         */

        command.add("-master_pl_name");
        command.add("master.m3u8");


        /*
         * ------------------------------------------------
         * HLS SEGMENT FILES
         * ------------------------------------------------
         */

        command.add("-hls_segment_filename");

        command.add(
                outputDirectory.resolve(
                        "%v_%03d.ts"
                ).toString()
        );


        /*
         * ------------------------------------------------
         * HLS PLAYLIST
         * ------------------------------------------------
         */

        command.add(
                outputDirectory.resolve(
                        "%v.m3u8"
                ).toString()
        );


        /*
         * ------------------------------------------------
         * TRANSCRIPTION AUDIO
         * ------------------------------------------------
         *
         * This is a second FFmpeg output from the same
         * input/process.
         *
         * mono
         * 16 kHz
         * PCM signed 16-bit
         * WAV
         *
         * ------------------------------------------------
         */

        command.add("-map");
        command.add("0:a:0");

        command.add("-c:a");
        command.add("pcm_s16le");

        command.add("-ar");
        command.add("16000");

        command.add("-ac");
        command.add("1");

        command.add("-f");
        command.add("wav");

        command.add(audioFile.toString());


        /*
         * ------------------------------------------------
         * PRINT COMMAND
         * ------------------------------------------------
         */

        System.out.println(
                String.join(" ", command)
        );


        /*
         * ------------------------------------------------
         * RUN FFMPEG
         * ------------------------------------------------
         */

        ProcessBuilder processBuilder =
                new ProcessBuilder(command);

        processBuilder.redirectErrorStream(true);

        Process process =
                processBuilder.start();

        process.getInputStream()
                .transferTo(System.out);

        int exitCode =
                process.waitFor();

        if (exitCode != 0) {

            throw new RuntimeException(
                    "FFmpeg failed. Exit code: " +
                            exitCode
            );
        }

        return new TranscodeOutput(
                outputDirectory,
                audioFile
        );
    }


    /*
     * ------------------------------------------------
     * TRANSCODE OUTPUT
     * ------------------------------------------------
     */

    public record TranscodeOutput(
            Path outputDirectory,
            Path audioFile
    ) {
    }
}
//package com.ebut.transcoding.consumerService.transcoding;
//
//import com.ebut.transcoding.model.VideoVariant;
//import org.springframework.stereotype.Service;
//
//import java.io.IOException;
//import java.nio.file.Files;
//import java.nio.file.Path;
//import java.util.ArrayList;
//import java.util.List;
//
//@Service
//public class FFmpegService {
//
//    public void transcode(
//            Path input,
//            Path outputDirectory,
//            List<VideoVariant> variants,
//            int gopSize
//    ) throws IOException, InterruptedException {
//
//        Files.createDirectories(outputDirectory);
//
//        List<String> command = new ArrayList<>();
//
//        command.add("ffmpeg");
//        command.add("-y");
//
//        command.add("-i");
//        command.add(input.toString());
//
//        /*
//         * ------------------------------------------------
//         * FILTER
//         * ------------------------------------------------
//         */
//
//        StringBuilder filter = new StringBuilder();
//
//        filter.append("[0:v]split=")
//                .append(variants.size());
//
//        for (int i = 0; i < variants.size(); i++) {
//            filter.append("[v")
//                    .append(i)
//                    .append("]");
//        }
//
//        filter.append(";");
//
//        for (int i = 0; i < variants.size(); i++) {
//
//            VideoVariant variant = variants.get(i);
//
//            filter.append("[v")
//                    .append(i)
//                    .append("]")
//
//                    .append("scale=")
//                    .append(variant.width())
//                    .append(":")
//                    .append(variant.height())
//
//                    .append("[v")
//                    .append(i)
//                    .append("out]");
//
//            if (i < variants.size() - 1) {
//                filter.append(";");
//            }
//        }
//
//        command.add("-filter_complex");
//        command.add(filter.toString());
//
//        /*
//         * ------------------------------------------------
//         * MAP VIDEO + AUDIO
//         * ------------------------------------------------
//         */
//
//        for (int i = 0; i < variants.size(); i++) {
//
//            command.add("-map");
//            command.add("[v" + i + "out]");
//
//            command.add("-map");
//            command.add("0:a?");
//        }
//
//        /*
//         * ------------------------------------------------
//         * VIDEO ENCODER
//         * ------------------------------------------------
//         */
//
//        command.add("-c:v");
//        command.add("libx264");
//
//        command.add("-preset");
//        command.add("veryfast");
//
//        /*
//         * Bitrates
//         * ------------------------------------------------
//         */
//
//        for (int i = 0; i < variants.size(); i++) {
//
//            command.add("-b:v:" + i);
//            command.add(variants.get(i).bitrate());
//        }
//
//        /*
//         * GOP
//         * ------------------------------------------------
//         */
//
//        command.add("-g");
//        command.add(String.valueOf(gopSize));
//
//        command.add("-keyint_min");
//        command.add(String.valueOf(gopSize));
//
//        command.add("-sc_threshold");
//        command.add("0");
//
//        command.add("-force_key_frames");
//        command.add("expr:gte(t,n_forced*4)");
//
//        /*
//         * ------------------------------------------------
//         * AUDIO
//         * ------------------------------------------------
//         */
//
//        command.add("-c:a");
//        command.add("aac");
//
//        command.add("-b:a");
//        command.add("128k");
//
//        command.add("-ac");
//        command.add("2");
//
//        /*
//         * ------------------------------------------------
//         * HLS
//         * ------------------------------------------------
//         */
//
//        command.add("-f");
//        command.add("hls");
//
//        command.add("-hls_time");
//        command.add("10");
//
//        command.add("-hls_list_size");
//        command.add("0");
//
//        command.add("-hls_flags");
//        command.add("independent_segments");
//
//        /*
//         * ------------------------------------------------
//         * VARIANT MAP
//         * ------------------------------------------------
//         */
//
//        StringBuilder variantMap = new StringBuilder();
//
//        for (int i = 0; i < variants.size(); i++) {
//
//            if (i > 0) {
//                variantMap.append(" ");
//            }
//
//            variantMap
//                    .append("v:")
//                    .append(i)
//                    .append(",a:")
//                    .append(i)
//                    .append(",name:")
//                    .append(variants.get(i).label());
//        }
//
//        command.add("-var_stream_map");
//        command.add(variantMap.toString());
//
//        /*
//         * ------------------------------------------------
//         * MASTER PLAYLIST
//         * ------------------------------------------------
//         */
//
//        command.add("-master_pl_name");
//        command.add("master.m3u8");
//
//        /*
//         * ------------------------------------------------
//         * SEGMENT FILES
//         * ------------------------------------------------
//         */
//
//        command.add("-hls_segment_filename");
//
//        command.add(
//                outputDirectory.resolve(
//                        "%v_%03d.ts"
//                ).toString()
//        );
//
//        /*
//         * ------------------------------------------------
//         * PLAYLIST
//         * ------------------------------------------------
//         */
//
//        command.add(
//                outputDirectory.resolve(
//                        "%v.m3u8"
//                ).toString()
//        );
//
//        System.out.println(
//                String.join(" ", command)
//        );
//
//        /*
//         * ------------------------------------------------
//         * RUN
//         * ------------------------------------------------
//         */
//
//        ProcessBuilder processBuilder =
//                new ProcessBuilder(command);
//
//        processBuilder.redirectErrorStream(true);
//
//        Process process =
//                processBuilder.start();
//
//        process.getInputStream()
//                .transferTo(System.out);
//
//        int exitCode =
//                process.waitFor();
//
//        if (exitCode != 0) {
//
//            throw new RuntimeException(
//                    "FFmpeg failed. Exit code: " +
//                            exitCode
//            );
//        }
//    }
//}