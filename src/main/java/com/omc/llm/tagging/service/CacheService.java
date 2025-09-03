package com.omc.llm.tagging.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.omc.llm.tagging.model.TaggingRequest;
import com.omc.llm.tagging.model.TaggingResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class CacheService {

    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    private static final String CACHE_PREFIX = "tagging:";
    private static final Duration CACHE_TTL = Duration.ofHours(1);

    public TaggingResult getCachedTags(TaggingRequest request) {
        // Temporarily disable cache for testing
        return null;
    }

    public void cacheTaggingResult(TaggingRequest request, TaggingResult result) {
        try {
            String cacheKey = generateCacheKey(request);
            String resultJson = objectMapper.writeValueAsString(result);

            redisTemplate.opsForValue().set(cacheKey, resultJson, CACHE_TTL);
            log.debug("Cached result for key: {}", cacheKey);

        } catch (Exception e) {
            log.warn("Error caching result", e);
        }
    }

    private String generateCacheKey(TaggingRequest request) {
        try {
            String input = request.getUserSearchQuery() + "|" +
                    request.getProductContent() + "|" +
                    request.getCategory();

            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));

            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }

            return CACHE_PREFIX + hexString.toString();

        } catch (Exception e) {
            log.error("Error generating cache key", e);
            return CACHE_PREFIX + System.currentTimeMillis();
        }
    }
}