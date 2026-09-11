package com.ebut.transcoding.consumerService.trasncribing;

import com.ebut.transcoding.dto.TranscriptionResponse;
import com.google.genai.Client;
import com.google.genai.types.*;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Service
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

    public ResponseEntity<TranscriptionResponse> transcribeRequest(Resource audioFile) throws IOException {

        File fileUri = client.files.upload(
                audioFile.getFile(),
                UploadFileConfig.builder().mimeType("audio/wav").build());
        System.out.println("FILE URI IS : "+fileUri.uri());
        System.out.println("KICK OFF");
        Map<String, Object> requestBody =
        Map.of(
                "contents", List.of(
                        Map.of(
                                "parts", List.of(
                                        Map.of("text", "Transcribe this audio file with word timestamps."),
                                        Map.of(
                                                "file_data", Map.of(
                                                        "file_uri", fileUri,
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
        return restClient
                .post()
                .uri("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-transcribe:generateContent")
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", GOOGLE_API_KEY)
                .body(requestBody)
                .retrieve()
                .toEntity(TranscriptionResponse.class);
    }
}

