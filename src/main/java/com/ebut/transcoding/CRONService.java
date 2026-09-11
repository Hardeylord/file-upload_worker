package com.ebut.transcoding;

import org.springframework.data.redis.connection.stream.PendingMessagesSummary;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;

public class CRONService {
    private final RedisTemplate<String, Object> redisTemplate;

    public CRONService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Scheduled(cron = "${cron.schedular}")
    public void retryPEL() {
        PendingMessagesSummary pending = redisTemplate.opsForStream().pending(
                "transcoding_stream",
                "transcoding_group"
        );
    }
}
