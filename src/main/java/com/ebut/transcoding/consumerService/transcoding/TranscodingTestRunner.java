package com.ebut.transcoding.consumerService.transcoding;

import com.ebut.transcoding.model.TranscodeOutput;
import com.ebut.transcoding.model.VideoInfo;
import com.ebut.transcoding.model.VideoVariant;
import org.springframework.boot.CommandLineRunner;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class TranscodingTestRunner {

    private final FFprobeService ffprobeService;
    private final QualityLadderService qualityLadderService;
    private final FFmpegService ffmpegService;
    private final RedisTemplate<String, Object> redisTemplate;

    public TranscodingTestRunner(
            FFprobeService ffprobeService,
            QualityLadderService qualityLadderService,
            FFmpegService ffmpegService, RedisTemplate<String, Object> redisTemplate
    ) {
        this.ffprobeService = ffprobeService;
        this.qualityLadderService = qualityLadderService;
        this.ffmpegService = ffmpegService;
        this.redisTemplate = redisTemplate;
    }

//    @Override
    public TranscodeOutput transcode(Path path, RecordId messageId) throws Exception {

        Path input = Path.of(
//                "C:/Users/YOUR_NAME/Videos/test.mp4"
//                "C:\\Users\\Administrator\\AppData\\Local\\Temp\\video-8816454978626830202.mp4"
//       "C:\\Users\\Administrator\\Desktop\\linkdinpost\\RESUMABLE_POST.mp4"
                path.toUri()
        );

        Path output = Files.createTempDirectory("transcode-");
        System.out.println("Input: " + input);
        long bytesSize = Files.size(path);
        System.out.println("Output: " + output);

        VideoInfo info =ffprobeService.probe(input);

        System.out.println("Resolution: " +info.width() +"x" +info.height());

        System.out.println("FPS: " +info.frameRate());

        List<VideoVariant> variants =qualityLadderService.create(info.height());

        System.out.println("Variants: " + variants);
        List<String> resolutions = variants.stream().map(VideoVariant::label).toList();
        double duration = info.duration();
        int gopSize = (int) Math.floor(info.frameRate() * 4);

        ffmpegService.transcode(
                input,
                output,
                variants,
                gopSize
        );

        System.out.println("Transcoding complete!");
//        redisTemplate.opsForStream().acknowledge(
//                "transcoding_stream",
//                "transcoding_group",
//                messageId);

        System.out.println("Output directory: " +output);
//        return output;
        return new TranscodeOutput(resolutions, bytesSize, duration, output);
    }
}
