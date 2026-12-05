
package com.example.NotifyX.idempotency.repository;

import com.example.NotifyX.idempotency.entity.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface IdempotencyRecordRepository
        extends JpaRepository<IdempotencyRecord, UUID>,
        IdempotencyReservationRepository {

    Optional<IdempotencyRecord> findByClientIdAndIdempotencyKey(
            String clientId,
            String idempotencyKey
    );
}
