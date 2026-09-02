package com.ebut.transcoding.consumerService;

import com.ebut.transcoding.consumerService.transcoding.TranscodingTestRunner;
import com.ebut.transcoding.dto.TranscodeJob;
import com.ebut.transcoding.repo.UploadsRepo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;

@Slf4j
@Component
public class StreamConsumer implements StreamListener<String, MapRecord<String, String, String>> {

    private final S3Service s3Service;
    private final TranscodingTestRunner transcodingTestRunner;
    private final UploadsRepo uploadsRepo;
    public StreamConsumer(S3Service s3Service, TranscodingTestRunner transcodingTestRunner, UploadsRepo uploadsRepo) {
        this.s3Service = s3Service;
        this.transcodingTestRunner = transcodingTestRunner;
        this.uploadsRepo = uploadsRepo;
    }

    @Override
    public void onMessage(MapRecord<String, String, String> message) {

        RecordId recordId = message.getId();
        String jobId = message.getValue().get("jobId").replace("\"", "");
        String type = message.getValue().get("type").replace("\"", "");
        String videoId = message.getValue().get("videoId").replace("\"", "");
        String filename = message.getValue().get("input").replace("\"", "");

        var job = new TranscodeJob(jobId, type, videoId, filename);
        log.info("PROCESSING VIDE0 {}", filename);
        int markedProcessing = uploadsRepo.markProcessing(videoId);
        if (markedProcessing == 0) {
            uploadsRepo.markProcessing(videoId);
        }
        try {
            log.info("DOWNLOADING {}", filename);
            Path videoDIR = s3Service.downloadVideo(job);
            log.info("VIDEO DOWNLOADED, NOW TRANSCODING...");
            var transcodeDIR = transcodingTestRunner.transcode(videoDIR, recordId);
            log.info("VIDEO TRANSCODE SUCCESSFULLY");
            s3Service.uploadTranscode(filePath(filename), transcodeDIR.output());
            log.info("VIDEO TRANSCODE UPLOADED");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private void syncToDB() {

    }

    private String filePath(String input) {
        int decimalPart = input.lastIndexOf(".");
        String filename = input.substring(0, decimalPart);
        return filename+"/";
    }
}
