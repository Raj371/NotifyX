
package com.example.NotifyX.serviceclient.config;

import com.example.NotifyX.serviceclient.entity.ServiceClient;
import com.example.NotifyX.serviceclient.repository.ServiceClientRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;


/*
We need to register internal services in PostgreSQL.
We will not create a public API that lets anyone register themselves as a trusted service.
Instead, NotifyX will securely provision the initial service from environment variables during startup.

Spring Boot starts.
Bootstrap checks whether order-service already exists.
If it doesn't exist, NotifyX hashes its secret using BCrypt.
The hash and permissions are saved in PostgreSQL.
If it already exists, nothing is overwritten.
 */

@Component
@ConditionalOnProperty(
        name = "notifyx.bootstrap.enabled",
        havingValue = "true"
)
public class ServiceClientBootstrap implements ApplicationRunner {

    private final ServiceClientRepository repository;
    private final PasswordEncoder passwordEncoder;

    @Value("${notifyx.bootstrap.client-id}")
    private String clientId;

    @Value("${notifyx.bootstrap.client-secret}")
    private String clientSecret;

    @Value("${notifyx.bootstrap.scopes}")
    private String scopes;

    public ServiceClientBootstrap(
            ServiceClientRepository repository,
            PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(ApplicationArguments args) {

        if (clientSecret == null || clientSecret.isBlank()) {
            throw new IllegalStateException(
                    "Bootstrap client secret must be configured"
            );
        }

        if (repository.existsByClientId(clientId)) {
            return;
        }

        String secretHash = passwordEncoder.encode(clientSecret);

        ServiceClient serviceClient = new ServiceClient(
                clientId,
                secretHash,
                scopes
        );

        repository.save(serviceClient);
    }
}
