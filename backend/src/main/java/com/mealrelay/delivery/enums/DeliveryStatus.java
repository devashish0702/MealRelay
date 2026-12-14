package com.mealrelay.delivery.enums;

/**
 * Physical chain-of-custody lifecycle statuses for a {@code Delivery}.
 */
public enum DeliveryStatus {
    PENDING_ASSIGNMENT,
    ASSIGNED,
    PICKED_UP,
    IN_TRANSIT,
    DELIVERED,
    VERIFIED,
    FAILED,
    CANCELLED
}
