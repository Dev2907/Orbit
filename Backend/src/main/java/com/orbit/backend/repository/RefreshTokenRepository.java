package com.orbit.backend.repository;

import com.orbit.backend.entity.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from RefreshToken token where token.tokenHash = :tokenHash and token.expiresAt > :now")
	int deleteActiveToken(@Param("tokenHash") String tokenHash, @Param("now") Instant now);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from RefreshToken token where token.tokenHash = :tokenHash and token.user.id = :userId")
	int revokeTokenForUser(@Param("tokenHash") String tokenHash, @Param("userId") UUID userId);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("delete from RefreshToken token where token.expiresAt <= :now")
	int deleteExpired(@Param("now") Instant now);
}
