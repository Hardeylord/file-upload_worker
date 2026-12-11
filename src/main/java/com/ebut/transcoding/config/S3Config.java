package com.ebut.transcoding.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

@Configuration
public class S3Config {

    private final String accessKey = System.getenv("ACCESS_KEYID");
    private final String secretKey = System.getenv("SECRETKEY_ACCESS");

    private final String R2accessKey = System.getenv("R2_ACCESS_KEY_ID");
    private final String R2secretKey = System.getenv("R2_SECRET_ACCESS_KEY");
    private final String endpoint = System.getenv("R2_ENDPOINT");

    @Bean("AWS_CLIENT")
    public S3Client s3Client() {

        AwsBasicCredentials awsCredentials = AwsBasicCredentials.create(accessKey, secretKey);

        return S3Client.builder()
                .credentialsProvider(StaticCredentialsProvider.create(awsCredentials))
                .region(Region.EU_NORTH_1)
                .build();
    }

    @Bean("AWS_PRESIGNER")
    public S3Presigner s3Presigner() {

        AwsBasicCredentials awsCredentials = AwsBasicCredentials.create(accessKey, secretKey);

        return S3Presigner.builder()
                .credentialsProvider(StaticCredentialsProvider.create(awsCredentials))
                .region(Region.EU_NORTH_1)
                .build();
    }

    @Bean("CloudFlare_CLIENT")
    public S3Client buildS3Client() {
        AwsBasicCredentials credentials = AwsBasicCredentials.create(
                R2accessKey,
                R2secretKey
        );

        S3Configuration serviceConfiguration = S3Configuration.builder()
                .pathStyleAccessEnabled(true)
                .chunkedEncodingEnabled(false)
                .build();

        return S3Client.builder()
                .endpointOverride(URI.create(endpoint))
                .credentialsProvider(StaticCredentialsProvider.create(credentials))
                .region(Region.of("auto")) // Required by SDK but not used by R2
                .serviceConfiguration(serviceConfiguration)
                .build();
    }

    @Bean("CloudFlare_PRESIGNER")
    public S3Presigner buildS3Presigner() {
        AwsBasicCredentials credentials = AwsBasicCredentials.create(
                R2accessKey,
                R2secretKey
        );

        return S3Presigner.builder()
                .endpointOverride(URI.create(endpoint))
                .credentialsProvider(StaticCredentialsProvider.create(credentials))
                .region(Region.of("auto")) // Required by SDK but not used by R2
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(true)
                        .build())
                .build();
    }
}
