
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

import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final UserCreationTransactionService userCreationTransactionService;
    private final UserCache userCache;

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

        // 1. Check Redis first
        UserResponse cachedUser = userCache.get(userId);

        if (cachedUser != null) {
            return cachedUser;
        }

        // 2. Cache miss: fetch from PostgreSQL
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        // 3. Convert entity to response
        UserResponse response = toResponse(user);

        // 4. Populate Redis
        userCache.put(response);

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

    private void evictAfterCommit(UUID userId) {

        if (TransactionSynchronizationManager.isSynchronizationActive()) {

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            userCache.evict(userId);
                        }
                    }
            );

        } else {
            userCache.evict(userId);
        }
    }
}
