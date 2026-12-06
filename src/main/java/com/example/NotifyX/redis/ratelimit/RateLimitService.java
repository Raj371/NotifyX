
package com.example.NotifyX.redis.ratelimit;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RateLimitService {

    private static final int CAPACITY = 100;
    private static final double REFILL_RATE = 100.0 / 60.0;

    private static final String RATE_LIMIT_SCRIPT = """
            local key = KEYS[1]
            local capacity = tonumber(ARGV[1])
            local refillRate = tonumber(ARGV[2])
            local now = tonumber(ARGV[3])

            local bucket = redis.call('HMGET', key, 'tokens', 'lastRefill')

            local tokens = tonumber(bucket[1])
            local lastRefill = tonumber(bucket[2])

            if tokens == nil then
                tokens = capacity
                lastRefill = now
            end

            local elapsed = math.max(0, now - lastRefill)

            tokens = math.min(
                capacity,
                tokens + (elapsed * refillRate)
            )

            local allowed = 0

            if tokens >= 1 then
                tokens = tokens - 1
                allowed = 1
            end

            redis.call(
                'HSET', key,
                'tokens', tokens,
                'lastRefill', now
            )

            redis.call('EXPIRE', key, 120)

            return {allowed, math.floor(tokens)}
            """;

    private final StringRedisTemplate redisTemplate;
    private final CircuitBreaker redisCircuitBreaker;
    private final DefaultRedisScript<List> rateLimitScript;

    public RateLimitService(
            StringRedisTemplate redisTemplate,
            CircuitBreaker redisCircuitBreaker
    ) {
        this.redisTemplate = redisTemplate;
        this.redisCircuitBreaker = redisCircuitBreaker;

        this.rateLimitScript = new DefaultRedisScript<>();
        this.rateLimitScript.setScriptText(RATE_LIMIT_SCRIPT);
        this.rateLimitScript.setResultType(List.class);
    }

    public RateLimitResult isAllowed(String clientId) {

        String redisKey = "rate-limit:client:" + clientId;

        long currentTime = System.currentTimeMillis();

        List<?> result = redisCircuitBreaker.executeSupplier(
                () -> redisTemplate.execute(
                        rateLimitScript,
                        List.of(redisKey),
                        String.valueOf(CAPACITY),
                        String.valueOf(REFILL_RATE),
                        String.valueOf(currentTime)
                )
        );

        if (result == null || result.size() < 2) {
            throw new IllegalStateException(
                    "Failed to execute rate limit script"
            );
        }

        boolean allowed = Long.parseLong(
                result.get(0).toString()
        ) == 1;

        int remainingTokens = Integer.parseInt(
                result.get(1).toString()
        );

        return new RateLimitResult(allowed, remainingTokens);
    }

    public record RateLimitResult(
            boolean allowed,
            int remainingTokens
    ) {}
}
