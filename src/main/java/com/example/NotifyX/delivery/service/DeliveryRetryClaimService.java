
package com.example.NotifyX.delivery.service;

import com.example.NotifyX.delivery.entity.Delivery;
import com.example.NotifyX.delivery.repository.DeliveryRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class DeliveryRetryClaimService {

    private final DeliveryRepository deliveryRepository;

    DeliveryRetryClaimService(DeliveryRepository deliveryRepository) {
        this.deliveryRepository = deliveryRepository;
    }

    @Transactional
    public List<Delivery> claimDueDeliveries() {

        List<UUID> ids = deliveryRepository.findDueDeliveryIds();

        if (ids.isEmpty()) {
            return List.of();
        }

        deliveryRepository.claimDueDeliveries(ids);

        return deliveryRepository.findAllById(ids);
    }
}
