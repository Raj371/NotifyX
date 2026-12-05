
package com.example.NotifyX.notification.controller;

import com.example.NotifyX.notification.dto.CreateNotificationRequest;
import com.example.NotifyX.notification.dto.NotificationResponse;
import com.example.NotifyX.notification.service.NotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
@Validated
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(
            NotificationService notificationService
    ) {
        this.notificationService = notificationService;
    }

    @PostMapping
    public ResponseEntity<NotificationResponse> createNotification(
            @Valid @RequestBody CreateNotificationRequest request,

            @RequestHeader(
                    name = "Idempotency-Key",
                    required = true
            )
            @Size(max = 100, message = "Idempotency-Key must not exceed 100 characters")
            String idempotencyKey,

            Authentication authentication
    ) {
        idempotencyKey = idempotencyKey.trim();

        if (idempotencyKey.isBlank()) {
            throw new IllegalArgumentException(
                    "Idempotency-Key cannot be blank"
            );
        }

        String clientId = authentication.getName();

        NotificationResponse response =
                notificationService.createNotification(
                        request,
                        clientId,
                        idempotencyKey
                );

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    @GetMapping("/{notificationId}")
    public ResponseEntity<NotificationResponse> getNotification(
            @PathVariable UUID notificationId
    ) {
        NotificationResponse response =
                notificationService.getNotification(notificationId);

        return ResponseEntity.ok(response);
    }
}
