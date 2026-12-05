
package com.example.NotifyX.config;

import com.example.NotifyX.auth.filter.ServiceJwtAuthenticationFilter;
import com.example.NotifyX.redis.ratelimit.RateLimitFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    private final ServiceJwtAuthenticationFilter jwtAuthenticationFilter;
    private final RateLimitFilter rateLimitFilter;

    public SecurityConfig(ServiceJwtAuthenticationFilter jwtAuthenticationFilter,
                          RateLimitFilter rateLimitFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.rateLimitFilter = rateLimitFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)

                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint((request, response, ex) ->
                                response.sendError(
                                        HttpServletResponse.SC_UNAUTHORIZED,
                                        "Authentication required"
                                )
                        )
                        .accessDeniedHandler((request, response, ex) ->
                                response.sendError(
                                        HttpServletResponse.SC_FORBIDDEN,
                                        "Insufficient permissions"
                                )
                        )
                )

                .authorizeHttpRequests(auth -> auth

                        // Obtain service access token
                        .requestMatchers(HttpMethod.POST, "/api/v1/auth/token")
                        .permitAll()

                        // Monitoring
                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/prometheus"
                        ).permitAll()

                        // User APIs
                        .requestMatchers(HttpMethod.POST, "/api/v1/users")
                        .hasAuthority("users:write")

                        .requestMatchers(HttpMethod.GET, "/api/v1/users/*")
                        .hasAuthority("users:read")

                        // Preference APIs
                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/users/*/preferences"
                        ).hasAuthority("preferences:read")

                        .requestMatchers(
                                HttpMethod.PUT,
                                "/api/v1/users/*/preferences/*"
                        ).hasAuthority("preferences:write")

                        // Notification APIs
                        .requestMatchers(
                                HttpMethod.POST,
                                "/api/v1/notifications"
                        ).hasAuthority("notifications:write")

                        .requestMatchers(
                                HttpMethod.GET,
                                "/api/v1/notifications/*"
                        ).hasAuthority("notifications:read")

                        // Everything else remains blocked
                        .anyRequest().denyAll()
                )

                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                )
                .addFilterAfter(
                        rateLimitFilter,
                        ServiceJwtAuthenticationFilter.class
                );

        return http.build();
    }
}
