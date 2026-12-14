package com.mealrelay.admin.dto;

/**
 * Platform-wide operational metrics and KPI summary for the Admin dashboard.
 */
public record PlatformStatsResponse(
        long totalUsers,
        long activeUsers,
        long suspendedUsers,
        long providerUsers,
        long ngoUsers,
        long volunteerUsers,
        long totalOrganizations,
        long pendingOrganizations,
        long verifiedOrganizations,
        long rejectedOrganizations,
        long verifiedVolunteers,
        long availableVolunteers,
        long totalDonations,
        long activeDonations,
        long completedDonations,
        long expiredDonations,
        long cancelledDonations,
        long totalUnitsDonated,
        long totalUnitsRescued,
        double completionRatePercent,
        double expiryRatePercent,
        long totalClaims,
        long verifiedClaims,
        long totalDeliveries,
        long verifiedDeliveries,
        long failedDeliveries
) {
}
