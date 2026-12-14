package com.mealrelay.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import com.mealrelay.common.security.OtpService;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class OtpServiceTest {

    private final OtpService otpService = new OtpService(new BCryptPasswordEncoder());

    @Test
    void shouldGenerateSixDigitOtpHashWithoutPlaintextAndVerifyMatches() {
        String rawOtp = otpService.generateRawOtp();
        assertThat(rawOtp).matches("\\d{6}");

        String hash = otpService.hashOtp(rawOtp);
        assertThat(hash).isNotEqualTo(rawOtp);
        assertThat(hash).doesNotContain(rawOtp);
        assertThat(hash).startsWith("$2");

        assertThat(otpService.matches(rawOtp, hash)).isTrue();
        assertThat(otpService.matches("000000".equals(rawOtp) ? "000001" : "000000", hash)).isFalse();
    }

    @Test
    void shouldCapOtpExpiryAtDonationSafetyExpiry() {
        Instant now = Instant.now();
        Instant soonExpiry = now.plus(15, ChronoUnit.MINUTES);
        Instant laterExpiry = now.plus(10, ChronoUnit.HOURS);

        assertThat(otpService.computeExpiry(now, soonExpiry)).isEqualTo(soonExpiry);
        assertThat(otpService.computeExpiry(now, laterExpiry)).isBefore(laterExpiry);
    }
}
