package com.example.NotifyX.user.service;

import com.example.NotifyX.user.dto.CreateUserRequest;
import com.example.NotifyX.user.dto.UserResponse;
import com.example.NotifyX.user.entity.User;
import com.example.NotifyX.user.exception.UserAlreadyExistsException;
import com.example.NotifyX.user.exception.UserNotFoundException;
import com.example.NotifyX.user.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final UserCreationTransactionService userCreationTransactionService;
    public UserService(UserRepository userRepository,  UserCreationTransactionService userCreationTransactionService) {
        this.userRepository = userRepository;
        this.userCreationTransactionService = userCreationTransactionService;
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

            User savedUser = userCreationTransactionService.createUser(request, normalizedEmail);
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
    public UserResponse getUser(UUID id) {

        User user = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));

        return toResponse(user);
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
}