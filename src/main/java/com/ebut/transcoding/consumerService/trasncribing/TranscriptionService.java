package com.ebut.transcoding.consumerService.trasncribing;

import com.ebut.transcoding.dto.TranscriptionResponse;
import com.google.common.base.Supplier;
import com.google.genai.Client;
import com.google.genai.types.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.*;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class TranscriptionService {

    private final String GOOGLE_API_KEY= System.getenv("GOOGLE_API_KEY");
    private final String GOOGLE_AI_MODEL = System.getenv("GOOGLE_AI_MODEL");
    private final Client client;
    private final RestClient restClient;

    public TranscriptionService(Client client, RestClient restClient) {
        this.client = client;
        this.restClient = restClient;
    }

    public String transcribeAudio(Resource file) throws IOException {
        Part audioPart = Part.fromBytes(file.getContentAsByteArray(), "audio/wav");
        Part promptPart = Part.fromText("Transcribe this audio accurately without extra commentary.");

        GenerateContentResponse response = client.models.generateContent(
                GOOGLE_AI_MODEL,
                Content.fromParts(audioPart, promptPart),
                null
        );

        return response.text();
    }

    public TranscriptionResponse transcribeRequest(Resource audioFile, String videoId) throws IOException {
//"https://generativelanguage.googleapis.com/v1beta/files/epetk10rdunk"
        File fileUri = client.files.upload(
                audioFile.getFile(),
                UploadFileConfig.builder().mimeType("audio/wav").build());
        Map<String, Object> requestBody =
        Map.of(
                "contents", List.of(
                        Map.of(
                                "parts", List.of(
                                        Map.of("text", "Transcribe this audio file with word timestamps."),
                                        Map.of(
                                                "file_data", Map.of(
                                                        "file_uri", fileUri.uri(),
                                                        "mime_type", "audio/wav"
                                                )
                                        )
                                )
                        )
                ),
                "generationConfig",Map.of(
                        "audioTranscriptionConfig", Map.of(
                                "languageCodes", List.of("en-US"),
                                "wordTimestamp", true
                        )
                )
        );
        return retry(()-> restClient
                .post()
                .uri("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-transcribe:generateContent")
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", GOOGLE_API_KEY)
                .body(requestBody)
                .retrieve()
                .toEntity(TranscriptionResponse.class), videoId);
    }

    public static TranscriptionResponse retry(Supplier<ResponseEntity<TranscriptionResponse>> request, String videoId) {
        int maxAttempts = 4;
        log.info("SENDING TRANSCRIPTION REQUEST TO GEN AI FOR [job={}] AUDIO", videoId);
        for (int attempts = 1; attempts <= maxAttempts; attempts++) {
            try {
                TranscriptionResponse body = request.get().getBody();
                assert body != null;
                log.info("Audio TRANSCRIPTION REQUEST TO GEN AI FOR [job={}] AUDIO SUCCESSFUL", videoId);
                return new TranscriptionResponse(body.candidates(),false,"Success");
            } catch (HttpStatusCodeException e) {
                if (!isRetryable(e.getStatusCode())) {
                    log.error("Audio TRANSCRIPTION FOR [job={}] FAILED...", videoId, e);
                    return new TranscriptionResponse(null,true,e.getMessage());
                }
                if (attempts < maxAttempts) {
                    backOff(attempts, 2000L);
                }
            }catch (ResourceAccessException e) {
                if (attempts < maxAttempts) {
                    backOff(attempts, 2000L);
                }
            }
        }
        log.error("Audio TRANSCRIPTION FOR [job={}] FAILED...", videoId);
        return new TranscriptionResponse(null,true,"FAILED");
    }

    public static boolean isRetryable(HttpStatusCode statusCode) {
        return statusCode.value() == 408 || statusCode.value() == 429 || statusCode.value() >= 500;
    }

    public static void backOff(int attempts, Long baseDelay) {
        Long exponentialDelay = (long) (baseDelay * Math.pow(2, attempts-1));
        sleep(exponentialDelay);
    }

    public static void sleep(Long milliSec){
        try {
            Thread.sleep(milliSec);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }
}

