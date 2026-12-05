
package com.example.NotifyX.idempotency.repository;

public interface IdempotencyReservationRepository {

    boolean reserve(
            String clientId,
            String idempotencyKey,
            String requestHash
    );
}
