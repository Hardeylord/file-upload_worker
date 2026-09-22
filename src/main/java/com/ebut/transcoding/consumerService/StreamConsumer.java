package com.ebut.transcoding.consumerService;

import com.ebut.transcoding.consumerService.transcoding.TranscodingTestRunner;
import com.ebut.transcoding.dto.TranscodeJob;
import com.ebut.transcoding.model.JobRecord;
import com.ebut.transcoding.model.TranscodeOutput;
import com.ebut.transcoding.model.Video;
import com.ebut.transcoding.repo.UploadsRepo;
import com.ebut.transcoding.repo.VideoRepo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.ThreadPoolExecutor;

@Slf4j
@Component
public class StreamConsumer implements StreamListener<String, MapRecord<String, String, String>> {

    private final S3Service s3Service;
    private final TranscodingTestRunner transcodingTestRunner;
    private final UploadsRepo uploadsRepo;
    private final VideoRepo videoRepo;
    private final RedisTemplate<String, Object> redisTemplate;
    private final JobRegistry jobRegistry;
    private final TranscodingQueue transcodingQueue;
    private final AudioService audioService;
    private final ThreadPoolExecutor threadPoolExecutor;

    public StreamConsumer(S3Service s3Service, TranscodingTestRunner transcodingTestRunner, UploadsRepo uploadsRepo, VideoRepo videoRepo, RedisTemplate<String, Object> redisTemplate, JobRegistry jobRegistry, TranscodingQueue transcodingQueue, AudioService audioService, ThreadPoolExecutor threadPoolExecutor) {
        this.s3Service = s3Service;
        this.transcodingTestRunner = transcodingTestRunner;
        this.uploadsRepo = uploadsRepo;
        this.videoRepo = videoRepo;
        this.redisTemplate = redisTemplate;
        this.jobRegistry = jobRegistry;
        this.transcodingQueue = transcodingQueue;
        this.audioService = audioService;
        this.threadPoolExecutor = threadPoolExecutor;
    }

    @Override
    public void onMessage(MapRecord<String, String, String> message) {
        RecordId recordId = message.getId();
        String videoId = message.getValue().get("videoId").replace("\"", "");
        String type = message.getValue().get("type").replace("\"", "");
        String uploadId = message.getValue().get("uploadId").replace("\"", "");
        String filename = message.getValue().get("input").replace("\"", "");

        var job = new TranscodeJob(videoId, type, uploadId, filename);
        log.info("[job={}] video processing started [video={}]", videoId, filename);
        int markedProcessing = videoRepo.markProcessing(videoId);
        if (markedProcessing == 0) {
            log.warn("Could not mark video {} as PROCESSING, [uploadREF={}]", videoId, uploadId);
            return;
        }
        try {
            log.info("[job={}] Downloading video", videoId);
            Path videoDIR = s3Service.downloadVideo(job);
            log.info("VIDEO [job={}] DOWNLOADED SUCCESSFULLY TO [location ={}], NOW TRANSCODING...", videoId, videoDIR);
            var transcodeOutput = transcodingTestRunner.transcode(videoDIR, videoId);
            log.info("VIDEO [job={}] TRANSCODE SUCCESSFULLY", videoId);
//            perform audio transcription
            threadPoolExecutor.submit(()-> {
                try {
                    log.info("AUDIO TRANSCRIPTION for [job={}] started", videoId);
                    audioService.transcribeAudio(transcodeOutput.audioFile(), videoId);
                    log.info("AUDIO TRANSCRIPTION SUCCESSFUL [job={}]", videoId);
                } catch (Exception e) {
                    log.error("UNABLE TO COMPLETE AUDIO TRANSCRIPTION", e);
                }
            });
            s3Service.uploadTranscode(filePath(filename), transcodeOutput.output(), videoId);
            log.info("VIDEO TRANSCODE FOR [job={}] UPLOADED", videoId);
            syncToDB(transcodeOutput, videoId, filePath(filename));
            log.info("VIDEO {} SYNCED TO DATABASE", videoId);
//            uploadsRepo.markCompleted(uploadId);
            jobRegistry.markCompleted(videoId);
            XACK(recordId);
        } catch (Exception e) {
            Optional<JobRecord> jobRecord = jobRegistry.findRecord(videoId);
            if (jobRecord.isEmpty()) {
                log.error("VIDEO NOT AVAILABLE {}", videoId, e);
                return;
            }
            int totalAttempts = jobRecord.get().attempts();
            int maxAttempts = jobRecord.get().maxAttempts();
            if (totalAttempts < maxAttempts) {
                log.warn("VIDEO [job={}] RETRYING ", videoId, e);
                jobRegistry.markError(videoId,"FFMPEG FAILED","RETRYING");
                transcodingQueue.enqueue(new TranscodeJob(videoId, type, uploadId, filename));
                XACK(recordId);
            } else {
//                sendToDeadLetterQueue()
                XACK(recordId);
                videoRepo.markFailed(videoId);
                log.warn("VIDEO [job={}] FAILED ", videoId, e);
            }
        }
    }

    private void syncToDB(TranscodeOutput transcodeOutput, String videoId, String masterPlaylist) {
        log.info("SYNCING [job={}] TO DATABASE", videoId);
        Video video = videoRepo.findById(videoId).orElseThrow(() -> new RuntimeException("NO SUCH VIDEO"));
        video.setResolutions(transcodeOutput.resolution());
        video.setDuration(transcodeOutput.duration());
        video.setStatus("READY");
        video.setMasterplaylist(masterPlaylist+"master.m3u8");
        videoRepo.save(video);
    }

    private String filePath(String input) {
        int decimalPart = input.lastIndexOf(".");
        String filename = input.substring(0, decimalPart);
        return filename+"/";
    }

    private void XACK (RecordId recordId) {
        redisTemplate.opsForStream().acknowledge(
                "transcoding_stream",
                "transcoding_group",
                recordId
        );
    }
}
