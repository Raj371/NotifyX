
package com.example.NotifyX.notification.service;

import com.example.NotifyX.idempotency.entity.IdempotencyRecord;
import com.example.NotifyX.idempotency.entity.IdempotencyStatus;
import com.example.NotifyX.idempotency.service.IdempotencyService;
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
import java.util.UUID;

@Service
public class NotificationCreationTransactionService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final OutboxEventService outboxEventService;
    private final IdempotencyService idempotencyService;

    public NotificationCreationTransactionService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            OutboxEventService outboxEventService,
            IdempotencyService idempotencyService
    ) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.outboxEventService = outboxEventService;
        this.idempotencyService = idempotencyService;
    }

    @Transactional
    public Notification createNotification(
            CreateNotificationRequest request,
            String clientId,
            String idempotencyKey
    ) {

        // 1. Reserve the idempotency key.
        IdempotencyRecord idempotencyRecord =
                idempotencyService.reserve(
                        clientId,
                        idempotencyKey,
                        request
                );

        // 2. If this request was already completed,
        // return its original notification.
        if (idempotencyRecord.getStatus()
                == IdempotencyStatus.COMPLETED) {

            UUID notificationId =
                    idempotencyRecord.getNotificationId();

            return notificationRepository.findById(notificationId)
                    .orElseThrow(() ->
                            new IllegalStateException(
                                    "Original notification not found"
                            )
                    );
        }

        // 3. Fetch the recipient.
        User user = userRepository.findById(request.userId())
                .orElseThrow(() ->
                        new UserNotFoundException(request.userId())
                );

        // 4. Create notification.
        // API idempotency is now managed by idempotency_records.
        Notification notification = new Notification(
                user,
                request.templateCode(),
                request.payload(),
                null
        );

        Notification savedNotification =
                notificationRepository.saveAndFlush(notification);

        // 5. Create outbox event.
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

        // 6. Mark idempotency record completed.
        idempotencyService.complete(
                clientId,
                idempotencyKey,
                savedNotification.getId()
        );

        return savedNotification;
    }
}
