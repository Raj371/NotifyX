
package com.example.NotifyX.redis.cache;

import com.example.NotifyX.preference.entity.NotificationChannel;
import com.example.NotifyX.preference.entity.UserChannelPreference;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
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

    private static final String VERSION_KEY_PREFIX =
            "preferences:version:";

    private static final String PREFERENCE_KEY_PREFIX =
            "preferences:user:";

    private static final Duration CACHE_TTL =
            Duration.ofMinutes(10);

    private static final DefaultRedisScript<Long> UPDATE_VERSION_SCRIPT =
            new DefaultRedisScript<>("""
                    local current = redis.call('GET', KEYS[1])
                    local incoming = tonumber(ARGV[1])

                    if (not current) or incoming > tonumber(current) then
                        redis.call('SET', KEYS[1], ARGV[1], 'EX', ARGV[2])
                    else
                        redis.call('EXPIRE', KEYS[1], ARGV[2])
                    end

                    return tonumber(redis.call('GET', KEYS[1]))
                    """, Long.class);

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

    private String getVersionKey(UUID userId) {
        return VERSION_KEY_PREFIX + userId;
    }

    private String getPreferenceKey(UUID userId, long version) {
        return PREFERENCE_KEY_PREFIX + userId + ":v" + version;
    }

    // Read the current cached version.
    // Returns null when the key does not exist.
    public Long getVersion(UUID userId) {

        return redisCircuitBreaker.executeSupplier(() -> {

            String value = redisTemplate.opsForValue()
                    .get(getVersionKey(userId));

            if (value == null) {
                return null;
            }

            try {
                return Long.parseLong(value);
            } catch (NumberFormatException exception) {
                redisTemplate.delete(getVersionKey(userId));
                return null;
            }
        });
    }

    // Update version only when incoming version is newer.
    // Lua makes comparison and update atomic.
    public Long putVersion(UUID userId, long version) {

        return redisCircuitBreaker.executeSupplier(() -> {

            Long result = redisTemplate.execute(
                    UPDATE_VERSION_SCRIPT,
                    List.of(getVersionKey(userId)),
                    String.valueOf(version),
                    String.valueOf(CACHE_TTL.toSeconds())
            );

            if (result == null) {
                throw new IllegalStateException(
                        "Could not update preference cache version"
                );
            }

            return result;
        });
    }

    // Read preferences belonging to a particular version.
    public Map<NotificationChannel, CachedPreference> get(
            UUID userId,
            long version
    ) {

        Map<Object, Object> values =
                redisCircuitBreaker.executeSupplier(
                        () -> redisTemplate.opsForHash()
                                .entries(getPreferenceKey(userId, version))
                );

        if (values.isEmpty()) {
            return null;
        }

        if (values.size() != NotificationChannel.values().length) {
            evict(userId, version);
            return null;
        }

        Map<NotificationChannel, CachedPreference> result =
                new EnumMap<>(NotificationChannel.class);

        try {
            values.forEach((channel, value) -> {

                String[] parts = value.toString().split("\\|", 2);

                if (parts.length != 2) {
                    throw new IllegalArgumentException(
                            "Invalid cached preference value"
                    );
                }

                result.put(
                        NotificationChannel.valueOf(channel.toString()),
                        new CachedPreference(
                                Boolean.parseBoolean(parts[0]),
                                Instant.parse(parts[1])
                        )
                );
            });

            if (result.size() != NotificationChannel.values().length) {
                evict(userId, version);
                return null;
            }

        } catch (RuntimeException exception) {
            evict(userId, version);
            return null;
        }

        return result;
    }

    // Store preferences under a version-specific key.
    public void put(
            UUID userId,
            long version,
            List<UserChannelPreference> preferences
    ) {

        Map<String, String> values = new HashMap<>();

        preferences.forEach(preference ->
                values.put(
                        preference.getChannel().name(),
                        preference.isEnabled() + "|" +
                                preference.getUpdatedAt()
                )
        );

        String key = getPreferenceKey(userId, version);

        redisCircuitBreaker.executeRunnable(() -> {
            redisTemplate.delete(key);
            redisTemplate.opsForHash().putAll(key, values);
            redisTemplate.expire(key, CACHE_TTL);
        });
    }

    public void evict(UUID userId, long version) {

        redisCircuitBreaker.executeRunnable(
                () -> redisTemplate.delete(
                        getPreferenceKey(userId, version)
                )
        );
    }
}
