package com.example.NotifyX.outbox.repository;

import com.example.NotifyX.outbox.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    @Modifying
    @Query(value = """
        UPDATE outbox_events
        SET status = 'FAILED',
            last_error = 'Lease expired after maximum attempts',
            locked_at = NULL,
            locked_by = NULL
        WHERE status = 'PENDING'
          AND attempts >= :maxAttempts
          AND locked_at IS NOT NULL
          AND locked_at < CURRENT_TIMESTAMP - INTERVAL '5 minutes'
        """, nativeQuery = true)
    int markExpiredExhaustedEventsFailed(
            @Param("maxAttempts") int maxAttempts);


    @Modifying
    @Query(value = """
        UPDATE outbox_events
        SET locked_by = :workerId,
            locked_at = CURRENT_TIMESTAMP,
            attempts = attempts + 1
        WHERE id IN (
            SELECT id
            FROM outbox_events
            WHERE status = 'PENDING'
              AND attempts < :maxAttempts
              AND next_attempt_at <= CURRENT_TIMESTAMP
              AND (
                  locked_at IS NULL
                  OR locked_at < CURRENT_TIMESTAMP - INTERVAL '5 minutes'
              )
            ORDER BY next_attempt_at, created_at
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
        )
        """, nativeQuery = true)
    int claimBatch(
            @Param("workerId") String workerId,
            @Param("batchSize") int batchSize,
            @Param("maxAttempts") int maxAttempts);


    List<OutboxEvent> findAllByLockedByAndStatusOrderByCreatedAtAsc(
            String lockedBy,
            OutboxEvent.Status status);


    @Modifying
    @Query(value = """
        UPDATE outbox_events
        SET status = 'PUBLISHED',
            published_at = CURRENT_TIMESTAMP,
            locked_at = NULL,
            locked_by = NULL,
            last_error = NULL
        WHERE id = :eventId
          AND locked_by = :workerId
          AND status = 'PENDING'
          AND locked_at >= CURRENT_TIMESTAMP - INTERVAL '5 minutes'
        """, nativeQuery = true)
    int markPublishedIfOwned(
            @Param("eventId") UUID eventId,
            @Param("workerId") String workerId);


    @Modifying
    @Query(value = """
        UPDATE outbox_events
        SET next_attempt_at = :nextAttemptAt,
            last_error = :error,
            locked_at = NULL,
            locked_by = NULL
        WHERE id = :eventId
          AND locked_by = :workerId
          AND status = 'PENDING'
          AND locked_at >= CURRENT_TIMESTAMP - INTERVAL '5 minutes'
        """, nativeQuery = true)
    int scheduleRetryIfOwned(
            @Param("eventId") UUID eventId,
            @Param("workerId") String workerId,
            @Param("nextAttemptAt") Instant nextAttemptAt,
            @Param("error") String error);


    @Modifying
    @Query(value = """
        UPDATE outbox_events
        SET status = 'FAILED',
            last_error = :error,
            locked_at = NULL,
            locked_by = NULL
        WHERE id = :eventId
          AND locked_by = :workerId
          AND status = 'PENDING'
          AND locked_at >= CURRENT_TIMESTAMP - INTERVAL '5 minutes'
        """, nativeQuery = true)
    int markFailedIfOwned(
            @Param("eventId") UUID eventId,
            @Param("workerId") String workerId,
            @Param("error") String error);

    long countByStatus(OutboxEvent.Status status);
}