package com.example.NotifyX.auth.service;

import com.example.NotifyX.serviceclient.entity.ServiceClient;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {

    private static final String ISSUER = "NotifyX";
    private static final String AUDIENCE = "notifyx-api";
    private static final long EXPIRATION_SECONDS = 900;

    private final SecretKey signingKey;

    public JwtService(
            @Value("${security.jwt.secret}") String jwtSecret
    ) {
        byte[] keyBytes = Decoders.BASE64.decode(jwtSecret);
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    // Generate JWT
    public String generateToken(ServiceClient serviceClient) {

        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(EXPIRATION_SECONDS);

        return Jwts.builder()
                .subject(serviceClient.getClientId())
                .issuer(ISSUER)
                .audience()
                .add(AUDIENCE)
                .and()
                .claim("scope", serviceClient.getScopes())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey)
                .compact();
    }

    // Validate JWT and return its claims
    public Claims validateToken(String token) {

        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(ISSUER)
                .requireAudience(AUDIENCE)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        // Subject must identify a service
        if (claims.getSubject() == null ||
                claims.getSubject().isBlank()) {
            throw new JwtException("Invalid token subject");
        }

        // Scope must be present
        String scope = claims.get("scope", String.class);

        if (scope == null || scope.isBlank()) {
            throw new JwtException("Invalid token scope");
        }

        return claims;
    }

    public long getExpirationSeconds() {
        return EXPIRATION_SECONDS;
    }
}