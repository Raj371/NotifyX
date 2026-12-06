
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
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class UserPreferenceService {

    private final UserChannelPreferenceRepository preferenceRepository;
    private final UserRepository userRepository;
    private final PreferenceCache preferenceCache;

    private static final Logger log =
            LoggerFactory.getLogger(UserPreferenceService.class);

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

        evictAfterCommit(user.getId());
    }

    @Transactional(readOnly = true)
    public List<UserChannelPreference> getPreferences(UUID userId) {

        Map<NotificationChannel, CachedPreference> cached = null;

        try {
            cached = preferenceCache.get(userId);
        } catch (DataAccessException | CallNotPermittedException ex) {
            log.warn(
                    "Redis preference read failed for user {}. Falling back to PostgreSQL",
                    userId,
                    ex
            );
        }

        if (cached != null) {

            User user = userRepository.getReferenceById(userId);
            final Map<NotificationChannel, CachedPreference> cachedPreferences = cached;

            return Arrays.stream(NotificationChannel.values())
                    .map(channel -> {
                        CachedPreference preference = cachedPreferences.get(channel);

                        return new UserChannelPreference(
                                user,
                                channel,
                                preference.enabled(),
                                preference.updatedAt()
                        );
                    })
                    .toList();
        }

        if (!userRepository.existsById(userId)) {
            throw new UserNotFoundException(userId);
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

        User user = userRepository.getReferenceById(userId);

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

        try {
            preferenceCache.put(userId, preferences);
        } catch (DataAccessException | CallNotPermittedException ex) {
            log.warn(
                    "Redis preference cache write failed for user {}",
                    userId,
                    ex
            );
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

        UserChannelPreference updatedPreference =
                preferenceRepository
                        .findByUserIdAndChannel(userId, channel)
                        .orElseThrow(() ->
                                new IllegalStateException(
                                        "Preference missing after upsert: " + channel
                                ));

        evictAfterCommit(userId);

        return updatedPreference;
    }

    private void safeEvict(UUID userId) {
        try {
            preferenceCache.evict(userId);
        } catch (DataAccessException | CallNotPermittedException ex) {
            log.warn(
                    "Redis eviction failed for userPreference {}. Cache may remain stale until TTL",
                    userId,
                    ex
            );
        }
    }

    private void evictAfterCommit(UUID userId) {

        if (TransactionSynchronizationManager.isSynchronizationActive()) {

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            safeEvict(userId);
                        }
                    }
            );

        } else {
            safeEvict(userId);
        }
    }
}
