package com.mealrelay.delivery.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Request payload to create a delivery record for an accepted {@code CLAIMED} claim.
 */
public record CreateDeliveryRequest(
        @NotNull(message = "Claim ID is required")
        UUID claimId
) {
}
