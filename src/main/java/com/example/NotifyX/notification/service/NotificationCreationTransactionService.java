package com.example.NotifyX.notification.service;

import com.example.NotifyX.notification.dto.CreateNotificationRequest;
import com.example.NotifyX.notification.entity.Notification;
import com.example.NotifyX.notification.repository.NotificationRepository;
import com.example.NotifyX.outbox.service.OutboxEventService;
import com.example.NotifyX.user.entity.User;
import com.example.NotifyX.user.exception.UserNotFoundException;
import com.example.NotifyX.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class NotificationCreationTransactionService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final OutboxEventService outboxEventService;

    public NotificationCreationTransactionService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            OutboxEventService outboxEventService
    ) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.outboxEventService = outboxEventService;
    }

    @Transactional
    public Notification createNotification(
            CreateNotificationRequest request,
            String idempotencyKey
    ) {
        User user = userRepository.findById(request.userId())
                .orElseThrow(() ->
                        new UserNotFoundException(request.userId()));

        Notification notification = new Notification(
                user,
                request.templateCode(),
                request.payload(),
                idempotencyKey
        );

        Notification savedNotification =
                notificationRepository.saveAndFlush(notification);

        Map<String, Object> eventPayload = Map.of(
                "notificationId", savedNotification.getId().toString(),
                "userId", user.getId().toString(),
                "templateCode", savedNotification.getTemplateCode()
        );

        outboxEventService.createEvent(
                "NOTIFICATION",
                savedNotification.getId(),
                "NOTIFICATION_CREATED",
                eventPayload
        );

        return savedNotification;
    }
}