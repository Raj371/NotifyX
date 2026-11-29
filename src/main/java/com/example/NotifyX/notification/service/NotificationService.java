package com.example.NotifyX.notification.service;

import com.example.NotifyX.notification.dto.CreateNotificationRequest;
import com.example.NotifyX.notification.dto.NotificationResponse;
import com.example.NotifyX.notification.entity.Notification;
import com.example.NotifyX.notification.exception.NotificationNotFoundException;
import com.example.NotifyX.notification.repository.NotificationRepository;
import com.example.NotifyX.user.entity.User;
import com.example.NotifyX.user.exception.UserNotFoundException;
import com.example.NotifyX.user.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final NotificationCreationTransactionService notificationCreationTransactionService;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            NotificationCreationTransactionService notificationCreationTransactionService
    ) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.notificationCreationTransactionService = notificationCreationTransactionService;
    }

    public NotificationResponse createNotification(
            CreateNotificationRequest request,
            String idempotencyKey
    ) {
        var existing = notificationRepository.findByUserIdAndIdempotencyKey(
                request.userId(),
                idempotencyKey
        );

        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        User user = userRepository.findById(request.userId())
                .orElseThrow(() -> new UserNotFoundException(request.userId()));

        Notification notification = new Notification(
                user,
                request.templateCode(),
                request.payload(),
                idempotencyKey
        );

        try {
            Notification saved = notificationCreationTransactionService.createNotification(request, idempotencyKey);
            return toResponse(saved);
        } catch (DataIntegrityViolationException ex) {
            // Another concurrent request may have inserted the same key.
            var concurrentNotification =
                    notificationRepository.findByUserIdAndIdempotencyKey(
                            request.userId(),
                            idempotencyKey
                    );

            if (concurrentNotification.isPresent()) {
                return toResponse(concurrentNotification.get());
            }

            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public NotificationResponse getNotification(UUID notificationId) {

        Notification notification = notificationRepository
                .findById(notificationId)
                .orElseThrow(() ->
                        new NotificationNotFoundException(notificationId)
                );

        return toResponse(notification);
    }

    private NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getUser().getId(),
                notification.getTemplateCode(),
                notification.getStatus(),
                notification.getCreatedAt()
        );
    }
}