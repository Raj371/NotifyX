package com.example.NotifyX.auth.service;

import com.example.NotifyX.auth.dto.TokenRequest;
import com.example.NotifyX.auth.dto.TokenResponse;
import com.example.NotifyX.serviceclient.entity.ServiceClient;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final ServiceCredentialService serviceCredentialService;
    private final JwtService jwtService;

    public AuthService(
            ServiceCredentialService serviceCredentialService,
            JwtService jwtService
    ) {
        this.serviceCredentialService = serviceCredentialService;
        this.jwtService = jwtService;
    }

    public TokenResponse generateToken(TokenRequest request) {

        ServiceClient serviceClient =
                serviceCredentialService.verifyCredentials(
                        request.getClientId(),
                        request.getClientSecret()
                );

        String accessToken = jwtService.generateToken(serviceClient);

        return new TokenResponse(
                accessToken,
                "Bearer",
                jwtService.getExpirationSeconds()
        );
    }
}