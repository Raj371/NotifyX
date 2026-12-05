
package com.example.NotifyX.idempotency.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class IdempotencyReservationRepositoryImpl
        implements IdempotencyReservationRepository {

    private final JdbcTemplate jdbcTemplate;

    public IdempotencyReservationRepositoryImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean reserve(
            String clientId,
            String idempotencyKey,
            String requestHash
    ) {
        String sql = """
                INSERT INTO idempotency_records (
                    client_id,
                    idempotency_key,
                    request_hash,
                    status
                )
                VALUES (?, ?, ?, 'IN_PROGRESS')
                ON CONFLICT (client_id, idempotency_key)
                DO NOTHING
                """;

        int rowsInserted = jdbcTemplate.update(
                sql,
                clientId,
                idempotencyKey,
                requestHash
        );

        return rowsInserted == 1;
    }
}
