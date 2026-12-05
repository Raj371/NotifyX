package com.example.NotifyX.user.service;

import com.example.NotifyX.preference.service.UserPreferenceService;
import com.example.NotifyX.user.dto.CreateUserRequest;
import com.example.NotifyX.user.entity.User;
import com.example.NotifyX.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserCreationTransactionService {

    private final UserRepository userRepository;
    private final UserPreferenceService userPreferenceService;

    public UserCreationTransactionService(
            UserRepository userRepository,
            UserPreferenceService userPreferenceService
    ) {
        this.userRepository = userRepository;
        this.userPreferenceService = userPreferenceService;
    }

    @Transactional
    public User createUser(CreateUserRequest request, String normalizedEmail) {

        User user = new User(
                request.name(),
                normalizedEmail,
                request.phoneNumber()
        );

        User savedUser = userRepository.saveAndFlush(user);

        userPreferenceService.createDefaultPreferences(savedUser);

        return savedUser;
    }
}