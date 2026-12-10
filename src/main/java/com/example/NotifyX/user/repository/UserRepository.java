package com.example.NotifyX.user.repository;

import com.example.NotifyX.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String normalizedEmail);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
        UPDATE users
        SET preference_version = preference_version + 1,
            updated_at = CURRENT_TIMESTAMP
        WHERE id = :userId
        """, nativeQuery = true)
    int incrementPreferenceVersion(@Param("userId") UUID userId);
}
