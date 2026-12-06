
package com.example.NotifyX.user.service;

import com.example.NotifyX.redis.cache.UserCache;
import com.example.NotifyX.user.dto.CreateUserRequest;
import com.example.NotifyX.user.dto.UserResponse;
import com.example.NotifyX.user.entity.User;
import com.example.NotifyX.user.exception.UserAlreadyExistsException;
import com.example.NotifyX.user.exception.UserNotFoundException;
import com.example.NotifyX.user.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.springframework.dao.DataAccessException;

import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final UserCreationTransactionService userCreationTransactionService;
    private final UserCache userCache;
    private static final Logger log =
            LoggerFactory.getLogger(UserService.class);

    public UserService(
            UserRepository userRepository,
            UserCreationTransactionService userCreationTransactionService,
            UserCache userCache
    ) {
        this.userRepository = userRepository;
        this.userCreationTransactionService = userCreationTransactionService;
        this.userCache = userCache;
    }

    public UserResponse createUser(CreateUserRequest request) {

        String normalizedEmail = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new UserAlreadyExistsException(normalizedEmail);
        }

        try {
            User user = new User(
                    request.name(),
                    normalizedEmail,
                    request.phoneNumber()
            );

            User savedUser = userCreationTransactionService.createUser(
                    request,
                    normalizedEmail
            );

            return toResponse(savedUser);

        } catch (DataIntegrityViolationException ex) {

            var existingUser = userRepository.findByEmail(normalizedEmail);

            if (existingUser.isPresent()) {
                throw new UserAlreadyExistsException(normalizedEmail);
            }

            throw ex;
        }
    }


    @Transactional(readOnly = true)
    public UserResponse getUser(UUID userId) {

        // 1. Try Redis first
        try {
            UserResponse cachedUser = userCache.get(userId);

            if (cachedUser != null) {
                return cachedUser;
            }

        } catch (DataAccessException | CallNotPermittedException ex) {
            log.warn(
                    "Redis read failed for user {}. Falling back to PostgreSQL",
                    userId,
                    ex
            );
        }

        // 2. Fetch from PostgreSQL (cache miss or Redis failure)
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        UserResponse response = toResponse(user);

        // 3. Try populating Redis, but don't fail the request
        try {
            userCache.put(response);
        } catch (DataAccessException | CallNotPermittedException ex) {
            log.warn(
                    "Redis cache write failed for user {}. Returning database result",
                    userId,
                    ex
            );
        }

        return response;
    }


    private UserResponse toResponse(User user) {

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.getCreatedAt()
        );
    }

    private void safeEvict(UUID userId) {
        try {
            userCache.evict(userId);
        } catch (DataAccessException | CallNotPermittedException ex) {
            log.warn(
                    "Redis eviction failed for user {}. Cache may remain stale until TTL",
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
