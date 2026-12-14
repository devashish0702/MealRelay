-- V4: Replace plaintext OTP storage on deliveries with hashed OTP values and explicit OTP expiration timestamps.

ALTER TABLE deliveries
    DROP COLUMN IF EXISTS pickup_otp,
    DROP COLUMN IF EXISTS delivery_otp,
    ADD COLUMN IF NOT EXISTS pickup_otp_hash VARCHAR(255) NULL,
    ADD COLUMN IF NOT EXISTS delivery_otp_hash VARCHAR(255) NULL,
    ADD COLUMN IF NOT EXISTS pickup_otp_expires_at TIMESTAMPTZ NULL,
    ADD COLUMN IF NOT EXISTS delivery_otp_expires_at TIMESTAMPTZ NULL;
