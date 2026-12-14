-- Align donations table with the approved Donation Module fields, categories, and statuses

ALTER TABLE donations
    RENAME COLUMN title TO food_name;

ALTER TABLE donations
    RENAME COLUMN expires_at TO expiry_at;

ALTER TABLE donations
    RENAME COLUMN pickup_window_end TO pickup_deadline;

ALTER TABLE donations
    ALTER COLUMN pickup_window_start DROP NOT NULL;

ALTER TABLE donations
    ADD COLUMN state VARCHAR(100) NOT NULL DEFAULT '',
    ADD COLUMN image_url VARCHAR(500) NULL,
    ADD COLUMN food_safety_accepted BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE donations
    DROP CONSTRAINT chk_donations_food_category,
    DROP CONSTRAINT chk_donations_status,
    DROP CONSTRAINT chk_donations_pickup_window,
    DROP CONSTRAINT chk_donations_expiry_after_pickup,
    DROP CONSTRAINT chk_donations_prepared_before_expiry;

UPDATE donations SET status = 'AVAILABLE' WHERE status = 'OPEN';
UPDATE donations SET status = 'FULLY_CLAIMED' WHERE status = 'IN_TRANSIT';

ALTER TABLE donations
    ALTER COLUMN status SET DEFAULT 'AVAILABLE',
    ADD CONSTRAINT chk_donations_food_category CHECK (
        food_category IN ('COOKED_MEAL', 'PACKAGED_FOOD', 'BAKERY', 'FRUITS', 'VEGETABLES', 'OTHER')
    ),
    ADD CONSTRAINT chk_donations_status CHECK (
        status IN ('AVAILABLE', 'PARTIALLY_CLAIMED', 'FULLY_CLAIMED', 'EXPIRED', 'CANCELLED', 'COMPLETED')
    ),
    ADD CONSTRAINT chk_donations_expiry_after_pickup CHECK (pickup_deadline <= expiry_at),
    ADD CONSTRAINT chk_donations_prepared_before_expiry CHECK (prepared_at IS NULL OR prepared_at < expiry_at);

DROP INDEX IF EXISTS idx_donations_discovery;
DROP INDEX IF EXISTS idx_donations_expiry_job;

CREATE INDEX idx_donations_discovery
    ON donations (status, city, state, expiry_at)
    WHERE deleted_at IS NULL AND archived_at IS NULL;

CREATE INDEX idx_donations_expiry_job
    ON donations (expiry_at)
    WHERE status IN ('AVAILABLE', 'PARTIALLY_CLAIMED', 'FULLY_CLAIMED');
