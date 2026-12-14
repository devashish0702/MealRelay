package com.mealrelay.organization.dto;

import com.mealrelay.organization.enums.MemberRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for adding a staff user to an organization.
 */
public record AddMemberRequest(
        @NotBlank(message = "User email is required")
        @Email(message = "Email must be a valid email address")
        @Size(max = 150, message = "Email must not exceed 150 characters")
        String email,

        @NotNull(message = "Member role is required")
        MemberRole memberRole
) {
}
