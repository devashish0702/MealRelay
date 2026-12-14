package com.mealrelay.auth.dto;

import com.mealrelay.user.enums.UserRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload for public user registration ({@code PROVIDER}, {@code NGO}, or {@code VOLUNTEER}).
 */
public record RegisterRequest(
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid email address")
        @Size(max = 150, message = "Email must not exceed 150 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z\\d\\s])\\S{8,72}$",
                message = "Password must include uppercase, lowercase, digit, special character, and no spaces"
        )
        String password,

        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
        String fullName,

        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^[+0-9\\-\\s]{7,20}$", message = "Phone number format is invalid")
        String phone,

        @NotNull(message = "Role is required")
        UserRole role,

        @Valid
        OrganizationRegistrationRequest organization,

        @Valid
        VolunteerRegistrationRequest volunteerProfile
) {
}
