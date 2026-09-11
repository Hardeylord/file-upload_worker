package com.ebut.transcoding.consumerService.transcoding;

import com.ebut.transcoding.consumerService.trasncribing.TranscriptionService;
import com.ebut.transcoding.dto.SubtitleGenerator;
import com.ebut.transcoding.dto.TranscriptionResponse;
import com.ebut.transcoding.model.TranscodeOutput;
import com.ebut.transcoding.model.VideoInfo;
import com.ebut.transcoding.model.VideoVariant;
import com.google.genai.types.Transcription;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.audio.transcription.AudioTranscriptionOptions;
import org.springframework.ai.audio.transcription.TranscriptionModel;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Component
//public class TranscodingTestRunner{
    public class TranscodingTestRunner implements CommandLineRunner{
    private final FFprobeService ffprobeService;
    private final QualityLadderService qualityLadderService;
    private final FFmpegService ffmpegService;
    private final TranscriptionService transcriptionService;
    public TranscodingTestRunner(
            FFprobeService ffprobeService,
            QualityLadderService qualityLadderService,
            FFmpegService ffmpegService, TranscriptionService transcriptionService
    ) {
        this.ffprobeService = ffprobeService;
        this.qualityLadderService = qualityLadderService;
        this.ffmpegService = ffmpegService;
        this.transcriptionService = transcriptionService;
    }

    public TranscodeOutput transcode(Path path) throws Exception {

        Path input = Path.of(
//                "C:/Users/YOUR_NAME/Videos/test.mp4"
//                "C:\\Users\\Administrator\\AppData\\Local\\Temp\\video-8816454978626830202.mp4"
//       "C:\\Users\\Administrator\\Desktop\\linkdinpost\\RESUMABLE_POST.mp4"
                path.toUri()
        );

        Path output = Files.createTempDirectory("transcode-");
        System.out.println("Input: " + input);
        System.out.println("Output: " + output);

        VideoInfo info =ffprobeService.probe(input);

        System.out.println("Resolution: " +info.width() +"x" +info.height());

        System.out.println("FPS: " +info.frameRate());

        List<VideoVariant> variants =qualityLadderService.create(info.height());

        System.out.println("Variants: " + variants);
        List<String> resolutions = variants.stream().map(VideoVariant::label).toList();
        double duration = info.duration();
        int gopSize = (int) Math.floor(info.frameRate() * 4);

        FFmpegService.TranscodeOutput transcodeOutput = ffmpegService.transcode(
                input,
                output,
                variants,
                gopSize
        );

        System.out.println("Transcoding complete!");

        System.out.println("Output directory: " +output);
        System.out.println("Output directory from ffmpserv: " +transcodeOutput.outputDirectory());
        System.out.println("Output directory: " +transcodeOutput.audioFile());
//        return output;
        return new TranscodeOutput(resolutions, duration, output, transcodeOutput.audioFile());
    }

    @Override
    public void run(String... args) throws Exception {
        Resource audioFile = new FileSystemResource("C:\\Users\\ADMINI~1\\AppData\\Local\\Temp\\transcode-3856498166350247518\\audio.wav");
        log.info("AUDIO TRANSCRIBE JOB FOR {} STARTED", audioFile.getFilename());
        TranscriptionResponse response = transcriptionService.transcribeRequest(audioFile).getBody();
        System.out.println("TRANSCRIBED ::::: PROCESSING TRANSCRIPTION");
        log.info("TRANSCRIPTION FOR {}COMPLETED", audioFile.getFilename());
        assert response != null;
        List<TranscriptionResponse.WordInfo> words = response.candidates().getFirst()
                .content().parts().getFirst()
                .audioTranscription().words();

        List<SubtitleGenerator.SentenceCaption> fifteenSecCaptions =
                SubtitleGenerator.groupWordsByInterval(words, 15.0);

        fifteenSecCaptions.forEach(caption ->
                System.out.printf("[%s -> %s]%n%s%n%n",
                        caption.startOffset(),
                        caption.endOffset(),
                        caption.text())
        );
    }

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
