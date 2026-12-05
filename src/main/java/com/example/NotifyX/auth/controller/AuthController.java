package com.example.NotifyX.auth.controller;

import com.example.NotifyX.auth.dto.TokenRequest;
import com.example.NotifyX.auth.dto.TokenResponse;
import com.example.NotifyX.auth.service.AuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/token")
    public ResponseEntity<TokenResponse> generateToken(
            @RequestBody TokenRequest request
    ) {
        TokenResponse response = authService.generateToken(request);
        return ResponseEntity.ok(response);
    }
}