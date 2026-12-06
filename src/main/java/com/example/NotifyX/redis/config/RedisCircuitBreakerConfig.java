
package com.example.NotifyX.redis.config;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
public class RedisCircuitBreakerConfig {

    @Bean
    public CircuitBreakerConfig redisCircuitBreakerSettings() {
        return CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .build();
    }

    @Bean
    public CircuitBreakerRegistry redisCircuitBreakerRegistry(
            CircuitBreakerConfig redisCircuitBreakerSettings) {

        return CircuitBreakerRegistry.of(redisCircuitBreakerSettings);
    }

    @Bean
    public CircuitBreaker redisCircuitBreaker(
            CircuitBreakerRegistry registry) {

        return registry.circuitBreaker("redis");
    }
}
