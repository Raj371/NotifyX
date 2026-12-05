
package com.example.NotifyX.notification.service;

import com.example.NotifyX.notification.dto.CreateNotificationRequest;
import com.example.NotifyX.notification.dto.NotificationResponse;
import com.example.NotifyX.notification.entity.Notification;
import com.example.NotifyX.notification.exception.NotificationNotFoundException;
import com.example.NotifyX.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationCreationTransactionService notificationCreationTransactionService;

    public NotificationService(
            NotificationRepository notificationRepository,
            NotificationCreationTransactionService notificationCreationTransactionService
    ) {
        this.notificationRepository = notificationRepository;
        this.notificationCreationTransactionService =
                notificationCreationTransactionService;
    }

    public NotificationResponse createNotification(
            CreateNotificationRequest request,
            String clientId,
            String idempotencyKey
    ) {

        Notification notification =
                notificationCreationTransactionService.createNotification(
                        request,
                        clientId,
                        idempotencyKey
                );

        return toResponse(notification);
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
