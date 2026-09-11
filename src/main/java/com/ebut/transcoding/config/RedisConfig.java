package com.ebut.transcoding.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisPassword;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.jedis.JedisClientConfiguration;
import org.springframework.data.redis.connection.jedis.JedisConnectionFactory;
import org.springframework.data.redis.connection.stream.*;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.data.redis.stream.StreamMessageListenerContainer;
import org.springframework.data.redis.stream.Subscription;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;

@Configuration
public class RedisConfig {
//    private final StreamListener<String, MapRecord<String, String, String>> streamListener;
//    public RedisConfig(StreamListener<String, MapRecord<String, String, String>> streamListener) {
//        this.streamListener = streamListener;
//    }

    String host =System.getenv("REDIS_HOST");
    String port =System.getenv("REDIS_PORT");
    String password =System.getenv("REDIS_PASSWORD");

    @Bean
    public RedisConnectionFactory connectionFactory () {
        var config = new RedisStandaloneConfiguration();
        config.setHostName(host);
        config.setPort(Integer.parseInt(port));
        config.setPassword(RedisPassword.of(password));

        JedisClientConfiguration clientConfig = JedisClientConfiguration.builder()
                .build();

        return new JedisConnectionFactory(config, clientConfig);
    }

    @Bean
    public RedisTemplate<String, Object> redisTemplate (RedisConnectionFactory connectionFactory) {
        var template = new RedisTemplate<String, Object>();
        template.setConnectionFactory(connectionFactory);
        template.setKeySerializer(RedisSerializer.string());
        template.setHashKeySerializer(RedisSerializer.string());
        template.setValueSerializer(RedisSerializer.json());
        template.setHashValueSerializer(RedisSerializer.json());
        template.afterPropertiesSet();
        return template;
    }

    @Bean
    public Subscription subscription(RedisConnectionFactory redisConnectionFactory,
                                     StreamListener<String, MapRecord<String, String, String>> streamListener) throws UnknownHostException {
        StreamMessageListenerContainer.StreamMessageListenerContainerOptions<String, MapRecord<String, String, String>> options = StreamMessageListenerContainer
                .StreamMessageListenerContainerOptions
                .builder()
                .pollTimeout(Duration.ofSeconds(1))
                .build();
        var listenerContainer = StreamMessageListenerContainer
                .create(redisConnectionFactory, options);
        var subscription = listenerContainer.receive(
                Consumer.from("transcoding_group", InetAddress.getLocalHost().getHostName()),
                StreamOffset.create("transcoding_stream", ReadOffset.lastConsumed()),
                streamListener
        );
        listenerContainer.start();
        return subscription;
    }
}
