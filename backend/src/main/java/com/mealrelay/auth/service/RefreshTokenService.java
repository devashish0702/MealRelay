package com.mealrelay.auth.service;

import com.mealrelay.auth.entity.RefreshToken;
import com.mealrelay.auth.repository.RefreshTokenRepository;
import com.mealrelay.common.exception.ForbiddenActionException;
import com.mealrelay.common.exception.UnauthorizedException;
import com.mealrelay.config.JwtProperties;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages opaque refresh token creation, SHA-256 hashing, rotation, and revocation.
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int TOKEN_BYTE_LENGTH = 32;

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProperties jwtProperties;

    @Transactional
    public String issueRefreshToken(User user) {
        byte[] randomBytes = new byte[TOKEN_BYTE_LENGTH];
        SECURE_RANDOM.nextBytes(randomBytes);
        String rawToken = "rt_" + Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        RefreshToken entity = RefreshToken.builder()
                .user(user)
                .tokenHash(hashToken(rawToken))
                .expiresAt(Instant.now().plusSeconds(jwtProperties.refreshTokenTtlSeconds()))
                .revoked(false)
                .build();
        refreshTokenRepository.save(entity);
        return rawToken;
    }

    @Transactional
    public RotatedRefreshToken rotateRefreshToken(String rawToken) {
        RefreshToken existing = refreshTokenRepository.findByTokenHash(hashToken(rawToken))
                .orElseThrow(() -> new UnauthorizedException("INVALID_REFRESH_TOKEN", "Invalid refresh token"));

        if (existing.isRevoked() || existing.getExpiresAt().isBefore(Instant.now())) {
            throw new UnauthorizedException("INVALID_REFRESH_TOKEN", "Refresh token is expired or revoked");
        }

        User user = existing.getUser();
        if (user.getDeletedAt() != null || user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ForbiddenActionException("ACCOUNT_SUSPENDED", "User account is suspended or inactive");
        }

        existing.setRevoked(true);
        refreshTokenRepository.save(existing);

        String replacementRawToken = issueRefreshToken(user);
        return new RotatedRefreshToken(user, replacementRawToken);
    }

    @Transactional
    public void revokeTokenForUser(UUID userId, String rawToken) {
        RefreshToken existing = refreshTokenRepository.findByTokenHash(hashToken(rawToken))
                .orElseThrow(() -> new UnauthorizedException("INVALID_REFRESH_TOKEN", "Refresh token not found"));

        if (!existing.getUser().getId().equals(userId)) {
            throw new ForbiddenActionException("Cannot revoke another user's refresh token");
        }
        existing.setRevoked(true);
        refreshTokenRepository.save(existing);
    }

    @Transactional
    public void revokeAllForUser(UUID userId) {
        refreshTokenRepository.revokeAllActiveByUserId(userId);
    }

    public static String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    public record RotatedRefreshToken(User user, String refreshToken) {
    }
}
