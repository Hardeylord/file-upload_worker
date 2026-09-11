package com.ebut.transcoding.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {
    private final String GOOGLE_URI= System.getenv("GOOGLE_URI");
    @Bean
    public RestClient restClient() {
        return RestClient.builder()
//                .baseUrl(GOOGLE_URI)
//                .defaultHeader("Content-Type", "application/json")
                .build();
    }
}
