package com.jobtrack.backend.repository;

import com.jobtrack.backend.entity.PasswordResetToken;
import com.jobtrack.backend.entity.UserRole;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHashAndAccountType(String tokenHash, UserRole accountType);

    Optional<PasswordResetToken> findTopByAccountTypeAndAccountIdOrderByCreatedAtDesc(
            UserRole accountType,
            Long accountId
    );

    @Modifying
    @Query("""
            UPDATE PasswordResetToken t
            SET t.used = true, t.usedAt = :now
            WHERE t.accountType = :accountType
              AND t.accountId = :accountId
              AND t.used = false
            """)
    int invalidateActiveTokensForAccount(
            @Param("accountType") UserRole accountType,
            @Param("accountId") Long accountId,
            @Param("now") LocalDateTime now
    );
}
