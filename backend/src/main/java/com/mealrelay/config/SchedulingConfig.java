package com.mealrelay.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables scheduled background tasks such as automated donation expiry checks.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
