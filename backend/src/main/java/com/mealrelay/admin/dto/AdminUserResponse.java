package com.mealrelay.admin.dto;

import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import java.time.Instant;
import java.util.UUID;

/**
 * Safe admin projection of a {@link User}. Sensitive fields such as {@code passwordHash} are never exposed.
 */
public record AdminUserResponse(
        UUID id,
        String email,
        String fullName,
        String phone,
        UserRole role,
        AccountStatus accountStatus,
        Instant createdAt,
        Instant updatedAt
) {

    public static AdminUserResponse from(User user) {
        return new AdminUserResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.getRole(),
                user.getAccountStatus(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
