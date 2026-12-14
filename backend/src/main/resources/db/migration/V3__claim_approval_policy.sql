-- Support provider approval policy on donations and PENDING_APPROVAL / REJECTED statuses on claims

ALTER TABLE donations
    ADD COLUMN approval_policy VARCHAR(35) NOT NULL DEFAULT 'AUTO_APPROVE',
    ADD CONSTRAINT chk_donations_approval_policy CHECK (
        approval_policy IN ('AUTO_APPROVE', 'PROVIDER_APPROVAL_REQUIRED')
    );

ALTER TABLE claims
    DROP CONSTRAINT chk_claims_status,
    ADD CONSTRAINT chk_claims_status CHECK (
        status IN (
            'PENDING_APPROVAL',
            'CLAIMED',
            'REJECTED',
            'VOLUNTEER_ASSIGNED',
            'PICKED_UP',
            'DELIVERED',
            'VERIFIED',
            'CANCELLED',
            'EXPIRED'
        )
    );
