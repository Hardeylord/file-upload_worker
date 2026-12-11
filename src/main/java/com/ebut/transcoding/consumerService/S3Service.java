package com.ebut.transcoding.consumerService;

import com.ebut.transcoding.dto.TranscodeJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

@Slf4j
@Service
public class S3Service {
    private final S3Client s3Client;
    private final String bucket = System.getenv("AWS_BUCKET");
    public S3Service(@Qualifier("CloudFlare_CLIENT") S3Client s3Client) {
        this.s3Client = s3Client;
    }

    public Path downloadVideo(TranscodeJob job) throws IOException {
        String input = job.getInput();
        String key = input.replace("\"", "");
        Path path = Files.createTempFile(
                "video-",
                ".mp4"
        );
        try {
            ResponseInputStream<GetObjectResponse> inputStream =
                    s3Client.getObject(
                            GetObjectRequest.builder()
                                    .bucket(bucket)
                                    .key(key)
                                    .build()
                    );

            try (inputStream;
                 OutputStream outputStream = Files.newOutputStream(path)) {

                inputStream.transferTo(outputStream);
            }

            return path;

        } catch (S3Exception e) {
            Files.deleteIfExists(path);
            throw new RuntimeException(e);
        }
    }
    public void uploadTranscode(String keyPrefix, Path transcodeDir, String videoId) {
        log.info("UPLOADING [job={}] FROM [Location={}] TO S3 BUCKET", videoId, transcodeDir);
        try (Stream<Path> filesPath = Files.walk(transcodeDir)) {

            filesPath
                    .filter(Files::isRegularFile)
                    .forEach(file -> {

                        String relativePath =
                                transcodeDir
                                        .relativize(file)
                                        .toString()
                                        .replace(File.separator, "/");

                        String s3Key = keyPrefix + relativePath;

                        uploadToS3(file, s3Key, bucket);
                    });

        } catch (S3Exception | IOException e) {
            log.error("UPLOADING [job={}] FAILED",videoId, e);
            throw new RuntimeException(e);
        }
    }

    public void uploadToS3(Path file, String key, String bucket) {
//        log.info("UPLOADING {}", file.getFileName());
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .build(),
                RequestBody.fromFile(file)
        );
    }
}
