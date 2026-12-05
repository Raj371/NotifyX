package com.example.NotifyX.auth.service;

import com.example.NotifyX.serviceclient.entity.ServiceClient;
import com.example.NotifyX.serviceclient.repository.ServiceClientRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class ServiceCredentialService {

    private final ServiceClientRepository serviceClientRepository;
    private final PasswordEncoder passwordEncoder;

    public ServiceCredentialService(
            ServiceClientRepository serviceClientRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.serviceClientRepository = serviceClientRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public ServiceClient verifyCredentials(String clientId, String clientSecret) {

        ServiceClient serviceClient = serviceClientRepository
                .findByClientId(clientId)
                .orElseThrow(() ->
                        new BadCredentialsException("Invalid client credentials")
                );

        if (!serviceClient.isEnabled()) {
            throw new BadCredentialsException("Service client is disabled");
        }

        if (!passwordEncoder.matches(
                clientSecret,
                serviceClient.getClientSecretHash()
        )) {
            throw new BadCredentialsException("Invalid client credentials");
        }

        return serviceClient;
    }
}