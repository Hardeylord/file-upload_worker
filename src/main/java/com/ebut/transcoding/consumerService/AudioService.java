package com.ebut.transcoding.consumerService;

import com.ebut.transcoding.consumerService.trasncribing.TranscriptionService;
import com.ebut.transcoding.dto.SubtitleGenerator;
import com.ebut.transcoding.dto.TranscriptionResponse;
import com.ebut.transcoding.model.Video;
import com.ebut.transcoding.model.VideoTranscript;
import com.ebut.transcoding.repo.TranscriptRepo;
import com.ebut.transcoding.repo.VideoRepo;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class AudioService {

    private final TranscriptionService transcriptionService;
    private final TranscriptRepo transcriptRepo;
    private final VideoRepo videoRepo;

    public AudioService(TranscriptionService transcriptionService, TranscriptRepo transcriptRepo, VideoRepo videoRepo) {
        this.transcriptionService = transcriptionService;
        this.transcriptRepo = transcriptRepo;
        this.videoRepo = videoRepo;
    }

    public void transcribeAudio(Path audioSource, String videoId) throws Exception {
        Resource audioFile = new FileSystemResource(audioSource);

        log.info("AUDIO TRANSCRIBE JOB FOR {} STARTED", audioFile.getFilename());
        TranscriptionResponse response = transcriptionService.transcribeRequest(audioFile, videoId);
        if (response.candidates() == null) {
//            push to failed queue
            log.error("ERROR AUDIO TRANSCRIPTION FAILED {}", response);
            return;
        }
        log.info("TRANSCRIPTION FOR [job={}] COMPLETED", videoId);
        List<TranscriptionResponse.WordInfo> words = response.candidates().getFirst()
                .content().parts().getFirst()
                .audioTranscription().words();

        List<SubtitleGenerator.SentenceCaption> fifteenSecCaptions =
                SubtitleGenerator.groupWordsByInterval(words, 15.0);
        try {
            log.info("SAVING TRANSCRIPTION FOR [job={}] TO DB", videoId);
            Optional<Video> video = videoRepo.findById(videoId);
            List<VideoTranscript> captList = fifteenSecCaptions.stream().map(capt -> {
                VideoTranscript transcript = new VideoTranscript();
                transcript.setEnd(capt.endOffset());
                transcript.setStart(capt.startOffset());
                transcript.setText(capt.text());
                transcript.setVideo(video.get());
                return transcript;
            }).toList();
            transcriptRepo.saveAll(captList);
            log.info("TRANSCRIPTION FOR [job={}] SUCCESSFULLY ADDED TO DATABASE", videoId);
        } catch (RuntimeException exception) {
            log.error("ERROR TRANSCRIPTION UPLOAD FAILED FOR {}", videoId, exception);
            return;
        }

//        fifteenSecCaptions.forEach(caption ->
//                System.out.printf("[%.2fs -> %.2fs]%n%s%n%n",
//                        caption.startOffset(),
//                        caption.endOffset(),
//                        caption.text())
//        );
    }

}
