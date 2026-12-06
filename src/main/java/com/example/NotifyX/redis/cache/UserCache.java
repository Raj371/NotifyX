
package com.example.NotifyX.redis.cache;

import com.example.NotifyX.user.dto.UserResponse;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
public class UserCache {

    private static final String KEY_PREFIX = "user:";
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);

    private final StringRedisTemplate redisTemplate;
    private final CircuitBreaker redisCircuitBreaker;

    public UserCache(
            StringRedisTemplate redisTemplate,
            CircuitBreaker redisCircuitBreaker) {

        this.redisTemplate = redisTemplate;
        this.redisCircuitBreaker = redisCircuitBreaker;
    }

    private String getKey(UUID userId) {
        return KEY_PREFIX + userId;
    }

    public UserResponse get(UUID userId) {

        Map<Object, Object> values = redisCircuitBreaker.executeSupplier(
                () -> redisTemplate.opsForHash().entries(getKey(userId))
        );

        if (values.isEmpty()) {
            return null;
        }

        try {
            return new UserResponse(
                    UUID.fromString(values.get("id").toString()),
                    values.get("name").toString(),
                    values.get("email").toString(),
                    emptyToNull(values.get("phoneNumber").toString()),
                    Instant.parse(values.get("createdAt").toString())
            );
        } catch (RuntimeException exception) {
            evict(userId);
            return null;
        }
    }

    public void put(UserResponse user) {

        Map<String, String> values = new HashMap<>();

        values.put("id", user.id().toString());
        values.put("name", user.name());
        values.put("email", user.email());
        values.put(
                "phoneNumber",
                user.phoneNumber() == null ? "" : user.phoneNumber()
        );
        values.put("createdAt", user.createdAt().toString());

        String key = getKey(user.id());

        redisCircuitBreaker.executeRunnable(() -> {
            redisTemplate.delete(key);
            redisTemplate.opsForHash().putAll(key, values);
            redisTemplate.expire(key, CACHE_TTL);
        });
    }

    public void evict(UUID userId) {

        redisCircuitBreaker.executeRunnable(
                () -> redisTemplate.delete(getKey(userId))
        );
    }

    private String emptyToNull(String value) {
        return value.isEmpty() ? null : value;
    }
}
