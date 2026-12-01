package com.example.NotifyX.delivery.repository;

import com.example.NotifyX.delivery.entity.Delivery;
import java.util.List;
import java.util.UUID;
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

    @Modifying
    @Query(value = """
        UPDATE deliveries
        SET status = 'PROCESSING',
            updated_at = CURRENT_TIMESTAMP
        WHERE id = :deliveryId
          AND status = 'PENDING'
        """, nativeQuery = true)
    int claimIfPending(
            @Param("deliveryId") UUID deliveryId
    );
}