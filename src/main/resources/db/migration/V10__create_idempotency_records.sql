
CREATE TABLE idempotency_records (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    client_id VARCHAR(100) NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL,

    request_hash VARCHAR(64) NOT NULL,

    notification_id UUID,

    status VARCHAR(20) NOT NULL,

    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_idempotency_client
        FOREIGN KEY (client_id)
        REFERENCES service_clients(client_id),

    CONSTRAINT fk_idempotency_notification
        FOREIGN KEY (notification_id)
        REFERENCES notifications(id),

    CONSTRAINT uk_idempotency_client_key
        UNIQUE (client_id, idempotency_key),

    CONSTRAINT chk_idempotency_status
        CHECK (status IN ('IN_PROGRESS', 'COMPLETED'))
);

CREATE INDEX idx_idempotency_notification_id
    ON idempotency_records(notification_id);
