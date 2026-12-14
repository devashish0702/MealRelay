package com.mealrelay.admin.dto;

import com.mealrelay.admin.enums.VerificationTargetType;
import com.mealrelay.common.enums.VerificationStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Response payload confirming an admin verification or rejection decision.
 */
public record VerificationDecisionResponse(
        VerificationTargetType targetType,
        UUID targetId,
        VerificationStatus verificationStatus,
        Instant reviewedAt
) {
}
