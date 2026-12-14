package com.mealrelay.delivery.dto;

import jakarta.validation.constraints.Size;

/**
 * Optional request payload when marking a delivery as arrived at the NGO.
 */
public record DeliverRequest(
        @Size(max = 500, message = "Delivery notes must not exceed 500 characters")
        String deliveryNotes
) {
}
