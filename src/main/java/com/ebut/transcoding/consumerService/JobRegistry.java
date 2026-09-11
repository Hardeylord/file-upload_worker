package com.ebut.transcoding.consumerService;

import com.ebut.transcoding.model.JobRecord;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
public class JobRegistry {
    private final RedisTemplate<String, Object> redisTemplate;

    public JobRegistry(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    private final String KEY_PREFIX="transcode:job:";

    public Optional<JobRecord> findRecord(String key) {
        String hashKey = KEY_PREFIX+key;
        HashOperations<String, String, String> hashOPS = redisTemplate.opsForHash();
        Map<String, String> entries = hashOPS.entries(hashKey);
        if (entries.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new JobRecord(
                UUID.fromString(entries.get("id").replace("\"", "")),
                entries.get("type").replace("\"", ""),
                entries.get("status").replace("\"", ""),
                Integer.parseInt(entries.get("attempts").replace("\"", "")),
                Integer.parseInt(entries.get("maxAttempts").replace("\"", "")),
                entries.get("payload").replace("\"", ""),
                entries.get("result").replace("\"", ""),
                entries.get("error").replace("\"", ""),
                Instant.parse(entries.get("createdAt").replace("\"", "")),
                Instant.parse(entries.get("updatedAt").replace("\"", ""))
        ));
    }

    public void markError(String key, String Error, String result) {
        HashOperations<String, String, String> hashOPS = redisTemplate.opsForHash();
        String hashKey = KEY_PREFIX+key;
        hashOPS.increment(hashKey, "attempts", 1);
        hashOPS.put(hashKey,"error", Error);
        hashOPS.put(hashKey,"result", result);
        hashOPS.put(hashKey,"updatedAt", Instant.now().toString());
    }

    public void markCompleted (String key) {
        HashOperations<String, String, String> hashOPS = redisTemplate.opsForHash();
        String hashKey = KEY_PREFIX+key;
        hashOPS.put(hashKey, "status", "VIDEO TRANSCODE SUCCESSFUL");
        hashOPS.put(hashKey, "error", "");
        hashOPS.put(hashKey, "result", "VIDEO READY TO BE STREAMED");
        hashOPS.put(hashKey, "updatedAt", Instant.now().toString());
    }
}
