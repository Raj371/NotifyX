CREATE TABLE deliveries (
    id UUID PRIMARY KEY,

    notification_id UUID NOT NULL
        REFERENCES notifications(id),

    channel VARCHAR(20) NOT NULL,

    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',

    attempts INT NOT NULL DEFAULT 0,

    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    provider_message_id VARCHAR(255),

    last_error TEXT,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_delivery_notification_channel
        UNIQUE (notification_id, channel),

    CONSTRAINT chk_delivery_channel
        CHECK (channel IN ('EMAIL', 'SMS', 'PUSH')),

    CONSTRAINT chk_delivery_status
        CHECK (status IN (
            'PENDING',
            'PROCESSING',
            'SENT',
            'DELIVERED',
            'FAILED',
            'SKIPPED_PREFERENCE'
        ))
);

CREATE INDEX idx_deliveries_notification
    ON deliveries(notification_id);

CREATE INDEX idx_deliveries_pending
    ON deliveries(status, next_attempt_at);
