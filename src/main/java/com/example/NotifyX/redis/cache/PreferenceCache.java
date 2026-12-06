
package com.example.NotifyX.redis.cache;

import com.example.NotifyX.preference.entity.NotificationChannel;
import com.example.NotifyX.preference.entity.UserChannelPreference;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class PreferenceCache {

    private static final String KEY_PREFIX = "preferences:user:";
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);

    private final StringRedisTemplate redisTemplate;
    private final CircuitBreaker redisCircuitBreaker;

    public PreferenceCache(
            StringRedisTemplate redisTemplate,
            CircuitBreaker redisCircuitBreaker
    ) {
        this.redisTemplate = redisTemplate;
        this.redisCircuitBreaker = redisCircuitBreaker;
    }

    public record CachedPreference(
            boolean enabled,
            Instant updatedAt
    ) {}

    private String getKey(UUID userId) {
        return KEY_PREFIX + userId;
    }

    public Map<NotificationChannel, CachedPreference> get(UUID userId) {

        Map<Object, Object> values =
                redisCircuitBreaker.executeSupplier(
                        () -> redisTemplate.opsForHash().entries(getKey(userId))
                );

        if (values.isEmpty()) {
            return null;
        }

        if (values.size() != NotificationChannel.values().length) {
            evict(userId);
            return null;
        }

        Map<NotificationChannel, CachedPreference> result =
                new EnumMap<>(NotificationChannel.class);

        try {
            values.forEach((channel, value) -> {
                String[] parts = value.toString().split("\\|", 2);

                result.put(
                        NotificationChannel.valueOf(channel.toString()),
                        new CachedPreference(
                                Boolean.parseBoolean(parts[0]),
                                Instant.parse(parts[1])
                        )
                );
            });
        } catch (RuntimeException exception) {
            evict(userId);
            return null;
        }

        return result;
    }

    public void put(UUID userId, List<UserChannelPreference> preferences) {

        Map<String, String> values = new HashMap<>();

        preferences.forEach(preference ->
                values.put(
                        preference.getChannel().name(),
                        preference.isEnabled() + "|" +
                                preference.getUpdatedAt()
                )
        );

        String key = getKey(userId);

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
}
