package com.mealrelay.donation.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically transitions expired surplus donations to {@code EXPIRED}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DonationExpiryScheduler {

    private final DonationService donationService;

    @Scheduled(fixedDelay = 60_000)
    public void runExpiryScan() {
        int expiredCount = donationService.expireOverdueDonations();
        if (expiredCount > 0) {
            log.info("Expired {} overdue donation(s)", expiredCount);
        }
    }
}
