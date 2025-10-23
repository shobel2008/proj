package com.cognicx.ivx.configuration.redis;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;



@Configuration
public class RedisConfig {

    private static final Logger logger = LogManager.getLogger(RedisConfig.class);
    @Value("${spring.data.redis.host}")
    private String redisHost;

    @Value("${spring.data.redis.port}")
    private int redisPort;

    @Value("${spring.data.redis.password}")
    private String redisPassword;

    @Bean
    public RedisConnectionFactory redisConnectionFactory() {
        RedisStandaloneConfiguration redisConfig = new RedisStandaloneConfiguration();
        redisConfig.setHostName(redisHost);
        redisConfig.setPort(redisPort);

        if (!redisPassword.isEmpty()) {
            redisConfig.setPassword(redisPassword);
        }
        logger.info("Configuring Redis connection to {}:{}", redisHost, redisPort);

        return new LettuceConnectionFactory(redisConfig);
    }

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory redisConnectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(redisConnectionFactory);
        template.setKeySerializer(new StringRedisSerializer());
        template.setValueSerializer(new GenericJackson2JsonRedisSerializer());
        template.setHashKeySerializer(new StringRedisSerializer());
        template.setHashValueSerializer(new GenericJackson2JsonRedisSerializer());
        template.afterPropertiesSet();
        return template;
    }
    @Bean
    public CommandLineRunner redisConnectionConfirmation(RedisTemplate<String, Object> redisTemplate) {
        return args -> {
            try {
                // Test the connection by executing a simple Redis command
                String pingResult = redisTemplate.getConnectionFactory().getConnection().ping();
                logger.info("Successfully connected to Redis server at {}:{}", redisHost, redisPort);
                logger.info("Redis server response: {}", pingResult);
            } catch (Exception e) {
                logger.error("Failed to connect to Redis server at {}:{}", redisHost, redisPort);
                logger.error("Connection error: {}", e.getMessage());
            }
        };
    }
}
