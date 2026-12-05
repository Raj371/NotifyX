
package com.example.NotifyX.serviceclient.repository;

import com.example.NotifyX.serviceclient.entity.ServiceClient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ServiceClientRepository
        extends JpaRepository<ServiceClient, UUID> {

    Optional<ServiceClient> findByClientId(String clientId);

    boolean existsByClientId(String clientId);
}
