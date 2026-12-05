
package com.example.NotifyX.delivery.repository;

import com.example.NotifyX.delivery.entity.Delivery;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.example.NotifyX.delivery.enums.DeliveryStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface DeliveryRepository extends JpaRepository<Delivery, UUID> {

    List<Delivery> findAllByNotificationId(UUID notificationId);

    @Modifying
    @Query(value = """
            INSERT INTO deliveries (
                id,
                notification_id,
                channel,
                status
            )
            VALUES (
                :id,
                :notificationId,
                :channel,
                :status
            )
            ON CONFLICT (notification_id, channel) DO NOTHING
            """, nativeQuery = true)
    int insertIfNotExists(
            @Param("id") UUID id,
            @Param("notificationId") UUID notificationId,
            @Param("channel") String channel,
            @Param("status") String status
    );

    // Normal Kafka delivery claim.
    @Modifying
    @Query(value = """
            UPDATE deliveries
            SET status = 'PROCESSING',
                attempts = attempts + 1,
                updated_at = CURRENT_TIMESTAMP
            WHERE id = :deliveryId
              AND status = 'PENDING'
            """, nativeQuery = true)
    int claimIfPending(@Param("deliveryId") UUID deliveryId);

    // Select and lock up to 100 due deliveries.
    @Query(value = """
            SELECT id
            FROM deliveries
            WHERE status = 'PENDING'
              AND attempts > 0
              AND next_attempt_at <= CURRENT_TIMESTAMP
            ORDER BY next_attempt_at ASC
            LIMIT 100
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<UUID> findDueDeliveryIds();

    // Claim selected deliveries and increment attempts atomically.
    @Modifying
    @Query(value = """
            UPDATE deliveries
            SET status = 'PROCESSING',
                attempts = attempts + 1,
                updated_at = CURRENT_TIMESTAMP
            WHERE id IN (:ids)
              AND status = 'PENDING'
            """, nativeQuery = true)
    int claimDueDeliveries(@Param("ids") List<UUID> ids);


    // Find deliveries that have been PROCESSING for more than 2 minutes.
    // These deliveries may belong to a worker that crashed.
    @Query(value = """
            SELECT id
            FROM deliveries
            WHERE status = 'PROCESSING'
              AND updated_at < CURRENT_TIMESTAMP - INTERVAL '2 minutes'
              AND attempts < 3
            ORDER BY updated_at ASC
            LIMIT 100
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<UUID> findStaleProcessingDeliveryIds();

    // Recover stale deliveries so the retry scheduler can claim them again.
    @Modifying
    @Query(value = """
            UPDATE deliveries
            SET status = 'PENDING',
                next_attempt_at = CURRENT_TIMESTAMP,
                updated_at = CURRENT_TIMESTAMP,
                last_error = 'Processing lease expired'
            WHERE id IN (:ids)
              AND status = 'PROCESSING'
              AND attempts < 3
            """, nativeQuery = true)
    int recoverStaleDeliveries(@Param("ids") List<UUID> ids);


    // Find stale deliveries whose retry attempts are exhausted.
    @Query(value = """
            SELECT id
            FROM deliveries
            WHERE status = 'PROCESSING'
              AND updated_at < CURRENT_TIMESTAMP - INTERVAL '2 minutes'
              AND attempts >= 3
            ORDER BY updated_at ASC
            LIMIT 100
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<UUID> findExhaustedStaleDeliveryIds();

    // Mark exhausted stale deliveries as FAILED.
    @Modifying
    @Query(value = """
            UPDATE deliveries
            SET status = 'FAILED',
                last_error = 'Processing lease expired; maximum attempts exhausted',
                updated_at = CURRENT_TIMESTAMP
            WHERE id IN (:ids)
              AND status = 'PROCESSING'
              AND attempts >= 3
            """, nativeQuery = true)
    int failExhaustedStaleDeliveries(@Param("ids") List<UUID> ids);

    long countByStatus(DeliveryStatus status);

    long countByStatusAndUpdatedAtBefore(
            DeliveryStatus status,
            Instant cutoff
    );
}
