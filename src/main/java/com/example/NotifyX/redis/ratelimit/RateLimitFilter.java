
package com.example.NotifyX.redis.ratelimit;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitService rateLimitService;

    public RateLimitFilter(RateLimitService rateLimitService) {
        this.rateLimitService = rateLimitService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        // Skip requests without an authenticated service identity.
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {

            filterChain.doFilter(request, response);
            return;
        }

        String clientId = authentication.getName();

        RateLimitService.RateLimitResult result;

        try {
            result = rateLimitService.isAllowed(clientId);

        } catch (DataAccessException | CallNotPermittedException ex) {

            response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
            response.setContentType("application/json");
            response.getWriter().write(
                    """
                    {
                        "status": 503,
                        "error": "Service Unavailable",
                        "message": "Rate limiting service is temporarily unavailable. Please try again later."
                    }
                    """
            );
            return;
        }

        response.setHeader(
                "X-RateLimit-Remaining",
                String.valueOf(result.remainingTokens())
        );

        response.setHeader("X-RateLimit-Limit", "100");

        if (!result.allowed()) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType("application/json");
            response.getWriter().write(
                    """
                    {
                        "status": 429,
                        "error": "Too Many Requests",
                        "message": "Rate limit exceeded. Please try again later."
                    }
                    """
            );
            return;
        }

        filterChain.doFilter(request, response);
    }
}
