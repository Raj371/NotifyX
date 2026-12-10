
package com.example.NotifyX.preference.service;

import com.example.NotifyX.preference.entity.NotificationChannel;
import com.example.NotifyX.preference.entity.UserChannelPreference;
import com.example.NotifyX.preference.repository.UserChannelPreferenceRepository;
import com.example.NotifyX.redis.cache.PreferenceCache;
import com.example.NotifyX.redis.cache.PreferenceCache.CachedPreference;
import com.example.NotifyX.user.entity.User;
import com.example.NotifyX.user.exception.UserNotFoundException;
import com.example.NotifyX.user.repository.UserRepository;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class UserPreferenceService {

    private static final Logger log =
            LoggerFactory.getLogger(UserPreferenceService.class);

    private final UserChannelPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;
    private final PreferenceCache preferenceCache;

    public UserPreferenceService(
            UserChannelPreferenceRepository preferenceRepository,
            UserRepository userRepository,
            PreferenceCache preferenceCache
    ) {
        this.preferenceRepository = preferenceRepository;
        this.userRepository = userRepository;
        this.preferenceCache = preferenceCache;
    }

    @Transactional
    public void createDefaultPreferences(User user) {

        List<UserChannelPreference> preferences =
                Arrays.stream(NotificationChannel.values())
                        .map(channel ->
                                new UserChannelPreference(user, channel, true))
                        .toList();

        preferenceRepository.saveAll(preferences);

    }

    @Transactional(readOnly = true)
    public List<UserChannelPreference> getPreferences(UUID userId) {

        Long version = null;
        boolean redisAvailable = true;

        try {
            version = preferenceCache.getVersion(userId);
        } catch (DataAccessException | CallNotPermittedException ex) {
            redisAvailable = false;

            log.warn(
                    "Redis version read failed for user {}. Falling back to PostgreSQL",
                    userId,
                    ex
            );
        }

        if (version == null) {

            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new UserNotFoundException(userId));

            version = user.getPreferenceVersion();

            // Repopulate the Redis version key if Redis is available.
            if (redisAvailable) {
                try {
                    preferenceCache.putVersion(userId, version);
                } catch (DataAccessException | CallNotPermittedException ex) {
                    redisAvailable = false;

                    log.warn(
                            "Redis version cache write failed for user {}",
                            userId,
                            ex
                    );
                }
            }
        }

        if (redisAvailable) {
            try {
                Map<NotificationChannel, CachedPreference> cached =
                        preferenceCache.get(userId, version);

                if (cached != null) {
                    User user = userRepository.getReferenceById(userId);

                    return Arrays.stream(NotificationChannel.values())
                            .map(channel -> {
                                CachedPreference preference = cached.get(channel);

                                return new UserChannelPreference(
                                        user,
                                        channel,
                                        preference.enabled(),
                                        preference.updatedAt()
                                );
                            })
                            .toList();
                }

            } catch (DataAccessException | CallNotPermittedException ex) {
                redisAvailable = false;

                log.warn(
                        "Redis preference read failed for user {}. Falling back to PostgreSQL",
                        userId,
                        ex
                );
            }
        }

        Map<NotificationChannel, UserChannelPreference> existingPreferences =
                new EnumMap<>(NotificationChannel.class);

        preferenceRepository.findAllByUserId(userId)
                .forEach(preference ->
                        existingPreferences.put(
                                preference.getChannel(),
                                preference
                        )
                );

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        List<UserChannelPreference> preferences =
                Arrays.stream(NotificationChannel.values())
                        .map(channel -> {
                            UserChannelPreference existing =
                                    existingPreferences.get(channel);

                            if (existing != null) {
                                return existing;
                            }

                            return new UserChannelPreference(
                                    user,
                                    channel,
                                    true
                            );
                        })
                        .toList();

        if (redisAvailable) {
            try {
                preferenceCache.put(userId, version, preferences);
            } catch (DataAccessException | CallNotPermittedException ex) {
                log.warn(
                        "Redis preference cache write failed for user {}",
                        userId,
                        ex
                );
            }
        }

        return preferences;
    }

    @Transactional
    public UserChannelPreference updatePreference(
            UUID userId,
            NotificationChannel channel,
            boolean enabled
    ) {

        if (!userRepository.existsById(userId)) {
            throw new UserNotFoundException(userId);
        }

        preferenceRepository.upsertPreference(
                userId,
                channel.name(),
                enabled
        );

        int updatedUsers =
                userRepository.incrementPreferenceVersion(userId);

        if (updatedUsers != 1) {
            throw new IllegalStateException(
                    "Could not increment preference version for user: " + userId
            );
        }

        long newVersion = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId))
                .getPreferenceVersion();

        UserChannelPreference updatedPreference =
                preferenceRepository
                        .findByUserIdAndChannel(userId, channel)
                        .orElseThrow(() ->
                                new IllegalStateException(
                                        "Preference missing after upsert: " + channel
                                ));

        updateRedisVersionAfterCommit(userId, newVersion);

        return updatedPreference;
    }

    private void updateRedisVersionAfterCommit(
            UUID userId,
            long newVersion
    ) {

        Runnable update = () -> {
            try {
                preferenceCache.putVersion(userId, newVersion);
            } catch (DataAccessException | CallNotPermittedException ex) {
                log.warn(
                        "Redis version update failed for user {}. " +
                                "PostgreSQL version is {}. Redis may remain stale until TTL expires",
                        userId,
                        newVersion,
                        ex
                );
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            update.run();
                        }
                    }
            );

        } else {
            update.run();
        }
    }
}
