package com.ebut.transcoding.consumerService.transcoding;

import com.ebut.transcoding.consumerService.trasncribing.TranscriptionService;
import com.ebut.transcoding.model.*;
import com.ebut.transcoding.repo.TranscriptRepo;
import com.ebut.transcoding.repo.VideoRepo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Slf4j
@Component
public class TranscodingTestRunner{
//    public class TranscodingTestRunner implements CommandLineRunner{
    private final FFprobeService ffprobeService;
    private final QualityLadderService qualityLadderService;
    private final FFmpegService ffmpegService;
    private final TranscriptionService transcriptionService;
    private final TranscriptRepo transcriptRepo;
    private final VideoRepo videoRepo;
    public TranscodingTestRunner(
            FFprobeService ffprobeService,
            QualityLadderService qualityLadderService,
            FFmpegService ffmpegService, TranscriptionService transcriptionService,
            TranscriptRepo transcriptRepo, VideoRepo videoRepo) {
        this.ffprobeService = ffprobeService;
        this.qualityLadderService = qualityLadderService;
        this.ffmpegService = ffmpegService;
        this.transcriptionService = transcriptionService;
        this.transcriptRepo = transcriptRepo;
        this.videoRepo = videoRepo;
    }

    public TranscodeOutput transcode(Path path, String videoId) throws Exception {
        log.info("VIDEO [job={}] NOW TRANSCODING...", videoId);
        Path input = Path.of(path.toUri());

        Path output = Files.createTempDirectory("transcode-");
        log.info("Input PATH: {} FOR [job{}]", input, videoId);
        log.info("Output PATH: {} FOR [job{}]", output, videoId);

        VideoInfo info =ffprobeService.probe(input);

//        System.out.println("Resolution: " +info.width() +"x" +info.height());
        log.info("Resolution:  {} x {} FOR [job{}]", info.width(), info.height(), videoId);
//        System.out.println("FPS: " +info.frameRate());
        log.info("FPS: {} FOR [job{}]", info.frameRate(), videoId);

        List<VideoVariant> variants =qualityLadderService.create(info.height());

//        System.out.println("Variants: " + variants);
        log.info("Variants: {} FOR [job{}]", variants, videoId);
        List<String> resolutions = variants.stream().map(VideoVariant::label).toList();
        double duration = info.duration();
        int gopSize = (int) Math.floor(info.frameRate() * 4);

        FFmpegService.TranscodeOutput transcodeOutput = ffmpegService.transcode(
                input,
                output,
                variants,
                gopSize
        );

//        System.out.println("Transcoding complete!");

        log.info("Transcoding complete! FOR [job{}]", videoId);

//        System.out.println("Output directory: " +output);
//        System.out.println("Output directory from ffmpserv: " +transcodeOutput.outputDirectory());
//        System.out.println("Output directory: " +transcodeOutput.audioFile());
//        return output;
        return new TranscodeOutput(resolutions, duration, output, transcodeOutput.audioFile());
    }

//    public void run(String... args) throws Exception {
//        Resource audioFile = new FileSystemResource("C:\\Users\\ADMINI~1\\AppData\\Local\\Temp\\transcode-3856498166350247518\\audio.wav");
//        log.info("AUDIO TRANSCRIBE JOB FOR {} STARTED", audioFile.getFilename());
//        TranscriptionResponse response = transcriptionService.transcribeRequest(audioFile);
//        if (response.candidates() == null) {
////            push to failed queue
//            System.out.println("AUDIO TRANSCRIPTION FAILED");
//            System.out.println(response.message());
//            return;
//        }
//        System.out.println("TRANSCRIBED ::::: PROCESSING TRANSCRIPTION");
//        log.info("TRANSCRIPTION FOR {}COMPLETED", audioFile.getFilename());
//        List<TranscriptionResponse.WordInfo> words = response.candidates().getFirst()
//                .content().parts().getFirst()
//                .audioTranscription().words();
//
//        List<SubtitleGenerator.SentenceCaption> fifteenSecCaptions =
//                SubtitleGenerator.groupWordsByInterval(words, 15.0);
//        try {
//            Optional<Video> video = videoRepo.findById("b79307c2-4fb2-419c-8020-be240ed6216f");
//            List<VideoTranscript> captList = fifteenSecCaptions.stream().map(capt -> {
//                VideoTranscript transcript = new VideoTranscript();
//                transcript.setEnd(capt.endOffset());
//                transcript.setStart(capt.startOffset());
//                transcript.setText(capt.text());
//                transcript.setVideo(video.get());
//                return transcript;
//            }).toList();
//            transcriptRepo.saveAll(captList);
//            System.out.println("DONE");
//        } catch (RuntimeException exception) {
//            System.out.println(exception+"");
//            return;
//        }
//
//        fifteenSecCaptions.forEach(caption ->
//                System.out.printf("[%.2fs -> %.2fs]%n%s%n%n",
//                        caption.startOffset(),
//                        caption.endOffset(),
//                        caption.text())
//        );
//    }

//    @Override
//    public void run(String... args) throws Exception {
//        Path input = Path.of(
//                "C:\\Users\\Administrator\\Desktop\\hls\\API Gateway.mp4"
//        );
//
//        Path output = Files.createTempDirectory("transcode-");
//        System.out.println("Input: " + input);
//        System.out.println("Output: " + output);
//
//        VideoInfo info =ffprobeService.probe(input);
//
//        System.out.println("Resolution: " +info.width() +"x" +info.height());
//
//        System.out.println("FPS: " +info.frameRate());
//
//        List<VideoVariant> variants =qualityLadderService.create(info.height());
//
//        System.out.println("Variants: " + variants);
//        List<String> resolutions = variants.stream().map(VideoVariant::label).toList();
//        double duration = info.duration();
//        int gopSize = (int) Math.floor(info.frameRate() * 4);
//
//        FFmpegService.TranscodeOutput transcodeOutput = ffmpegService.transcode(
//                input,
//                output,
//                variants,
//                gopSize
//        );
//
//        System.out.println("Transcoding complete!");
//
//        System.out.println("Output directory: " +output);
//        System.out.println("Output directory from ffmpserv: " +transcodeOutput.outputDirectory());
//        System.out.println("Output directory: " +transcodeOutput.audioFile());
//    }
}
