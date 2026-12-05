
package com.example.NotifyX.delivery.provider;

import com.example.NotifyX.delivery.entity.Delivery;
import com.example.NotifyX.notification.entity.Notification;
import com.example.NotifyX.notification.renderer.EmailTemplateRenderer;
import com.example.NotifyX.preference.entity.NotificationChannel;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Component
public class BrevoEmailProvider implements NotificationProvider {

    private final RestClient restClient;
    private final String apiKey;
    private final String senderEmail;
    private final String senderName;
    private final EmailTemplateRenderer emailTemplateRenderer;

    public BrevoEmailProvider(
            @Value("${brevo.api-key:}") String apiKey,
            @Value("${brevo.sender-email:}") String senderEmail,
            @Value("${brevo.sender-name:NotifyX}") String senderName,
            EmailTemplateRenderer emailTemplateRenderer
    ) {
        this.restClient = RestClient.builder()
                .baseUrl("https://api.brevo.com/v3")
                .build();

        this.apiKey = apiKey;
        this.senderEmail = senderEmail;
        this.senderName = senderName;
        this.emailTemplateRenderer = emailTemplateRenderer;
    }

    @Override
    public NotificationChannel getChannel() {
        return NotificationChannel.EMAIL;
    }

    @Override
    public String send(Notification notification, Delivery delivery)
            throws Exception {
        if (apiKey.isBlank() || senderEmail.isBlank()) {
            throw new IllegalStateException(
                    "Brevo API key or sender email is not configured"
            );
        }

        // Render business payload using the notification's template.
        EmailTemplateRenderer.EmailContent emailContent =
                emailTemplateRenderer.render(
                        notification.getTemplateCode(),
                        notification.getPayload()
                );

        // Build Brevo-specific request.
        Map<String, Object> request = new java.util.HashMap<>();

        request.put(
                "sender",
                Map.of("name", senderName, "email", senderEmail)
        );

        request.put("to", List.of(Map.of(
                "email", notification.getUser().getEmail(),
                "name", notification.getUser().getName()
        )));

        request.put("subject", emailContent.getSubject());
        request.put("textContent", emailContent.getBody());

        request.put("tags", List.of(
                "notifyx",
                delivery.getId().toString()
        ));

        Map<?, ?> response = restClient.post()
                .uri("/smtp/email")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .header("api-key", apiKey)
                .body(request)
                .retrieve()
                .body(Map.class);

        if (response == null || response.get("messageId") == null) {
            throw new IllegalStateException(
                    "Brevo did not return a message ID"
            );
        }

        return response.get("messageId").toString();
    }
}
