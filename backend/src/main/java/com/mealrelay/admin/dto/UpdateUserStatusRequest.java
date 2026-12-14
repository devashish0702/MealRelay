package com.mealrelay.admin.dto;

import com.mealrelay.user.enums.AccountStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Admin request to suspend or reactivate a user account with an audit reason.
 */
public record UpdateUserStatusRequest(
        @NotNull(message = "Account status is required")
        AccountStatus accountStatus,

        @NotBlank(message = "Reason is required")
        @Size(max = 255, message = "Reason must not exceed 255 characters")
        String reason
) {
}
