package com.mealrelay.claim.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Request payload for an NGO claiming a full or partial quantity on a donation.
 */
public record CreateClaimRequest(
        UUID organizationId,

        @NotNull(message = "Claimed quantity is required")
        @Min(value = 1, message = "Claimed quantity must be at least 1")
        Integer claimedQuantity,

        @Size(max = 1000, message = "Notes must not exceed 1000 characters")
        String notes
) {

    public CreateClaimRequest(Integer claimedQuantity, String notes) {
        this(null, claimedQuantity, notes);
    }
}
