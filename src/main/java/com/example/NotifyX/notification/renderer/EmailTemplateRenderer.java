
package com.example.NotifyX.notification.renderer;

import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class EmailTemplateRenderer {

    public EmailContent render(
            String templateCode,
            Map<String, Object> payload
    ) {
        if (templateCode == null || templateCode.isBlank()) {
            throw new IllegalArgumentException(
                    "Template code is required"
            );
        }

        if (payload == null) {
            throw new IllegalArgumentException(
                    "Template payload is required"
            );
        }

        return switch (templateCode) {
            case "ORDER_PLACED" -> renderOrderPlaced(payload);

            default -> throw new IllegalArgumentException(
                    "Unknown email template: " + templateCode
            );
        };
    }

    private EmailContent renderOrderPlaced(
            Map<String, Object> payload
    ) {
        String orderId = getRequiredValue(payload, "orderId");
        String amount = getRequiredValue(payload, "amount");
        String currency = getRequiredValue(payload, "currency");

        String subject = "Order " + orderId + " placed successfully";

        String body = "Your order " + orderId
                + " worth " + currency + " " + amount
                + " has been placed successfully.";

        return new EmailContent(subject, body);
    }

    private String getRequiredValue(
            Map<String, Object> payload,
            String key
    ) {
        Object value = payload.get(key);

        if (value == null || value.toString().isBlank()) {
            throw new IllegalArgumentException(
                    "Missing required template variable: " + key
            );
        }

        return value.toString();
    }

    public static class EmailContent {

        private final String subject;
        private final String body;

        public EmailContent(String subject, String body) {
            this.subject = subject;
            this.body = body;
        }

        public String getSubject() {
            return subject;
        }

        public String getBody() {
            return body;
        }
    }
}
