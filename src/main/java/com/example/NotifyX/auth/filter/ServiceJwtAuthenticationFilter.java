package com.example.NotifyX.auth.filter;

import com.example.NotifyX.auth.service.JwtService;
import com.example.NotifyX.serviceclient.entity.ServiceClient;
import com.example.NotifyX.serviceclient.repository.ServiceClientRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Component
public class ServiceJwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final ServiceClientRepository serviceClientRepository;

    public ServiceJwtAuthenticationFilter(
            JwtService jwtService,
            ServiceClientRepository serviceClientRepository
    ) {
        this.jwtService = jwtService;
        this.serviceClientRepository = serviceClientRepository;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {

        String path = request.getServletPath();

        return path.equals("/api/v1/auth/token")
                || path.equals("/actuator/health")
                || path.equals("/actuator/prometheus");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String authorizationHeader =
                request.getHeader("Authorization");

        // No Bearer token: continue.
        // SecurityConfig will decide whether the endpoint is allowed.
        if (authorizationHeader == null ||
                !authorizationHeader.startsWith("Bearer ")) {

            filterChain.doFilter(request, response);
            return;
        }

        String token = authorizationHeader.substring(7);

        try {
            // 1. Validate JWT signature and claims
            Claims claims = jwtService.validateToken(token);

            // 2. Extract calling service identity
            String clientId = claims.getSubject();

            // 3. Check that the service is still registered and enabled
            Optional<ServiceClient> clientOptional =
                    serviceClientRepository.findByClientId(clientId);

            if (clientOptional.isEmpty() ||
                    !clientOptional.get().isEnabled()) {

                response.sendError(
                        HttpServletResponse.SC_UNAUTHORIZED,
                        "Service client is invalid or disabled"
                );
                return;
            }

            // 4. Extract scopes from JWT
            String scopes = claims.get("scope", String.class);

            List<SimpleGrantedAuthority> authorities =
                    Arrays.stream(scopes.split("\\s+"))
                            .map(SimpleGrantedAuthority::new)
                            .toList();

            // 5. Create Spring Security authentication
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            clientId,
                            null,
                            authorities
                    );

            authentication.setDetails(
                    new WebAuthenticationDetailsSource()
                            .buildDetails(request)
            );

            // 6. Store authentication in SecurityContext
            SecurityContextHolder.getContext()
                    .setAuthentication(authentication);

            // 7. Continue request processing
            filterChain.doFilter(request, response);

        } catch (JwtException | IllegalArgumentException exception) {

            SecurityContextHolder.clearContext();

            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Invalid or expired access token"
            );
        }
    }
}