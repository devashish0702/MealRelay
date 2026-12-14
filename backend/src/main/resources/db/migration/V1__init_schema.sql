-- MealRelay Initial Normalized PostgreSQL Schema (UUID Primary Keys)
-- Aligns with docs/database-design.md and docs/database-constraints.md

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. USERS
CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    role VARCHAR(20) NOT NULL,
    account_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMPTZ NULL,
    CONSTRAINT chk_users_role CHECK (role IN ('PROVIDER', 'NGO', 'VOLUNTEER', 'ADMIN')),
    CONSTRAINT chk_users_account_status CHECK (account_status IN ('ACTIVE', 'SUSPENDED'))
);

CREATE UNIQUE INDEX uq_users_email_active
    ON users (LOWER(email))
    WHERE deleted_at IS NULL;

-- 2. ORGANIZATIONS (PROVIDER & NGO)
CREATE TABLE organizations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(150) NOT NULL,
    organization_type VARCHAR(20) NOT NULL,
    provider_subtype VARCHAR(30) NULL,
    registration_or_permit_number VARCHAR(100) NULL,
    address TEXT NOT NULL,
    city VARCHAR(100) NOT NULL,
    pincode VARCHAR(20) NOT NULL,
    latitude DECIMAL(9,6) NULL,
    longitude DECIMAL(9,6) NULL,
    service_radius_km INT NULL,
    beneficiary_capacity INT NULL,
    operating_hours VARCHAR(100) NULL,
    verification_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    verified_by_admin_id UUID NULL REFERENCES users(id) ON DELETE RESTRICT,
    verified_at TIMESTAMPTZ NULL,
    rejection_reason TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMPTZ NULL,
    CONSTRAINT chk_org_type CHECK (organization_type IN ('PROVIDER', 'NGO')),
    CONSTRAINT chk_org_provider_subtype CHECK (
        provider_subtype IS NULL OR provider_subtype IN ('RESTAURANT', 'HOTEL', 'HOSTEL', 'CANTEEN', 'OTHER')
    ),
    CONSTRAINT chk_org_type_subtype CHECK (
        (organization_type = 'PROVIDER' AND provider_subtype IS NOT NULL)
        OR (organization_type = 'NGO' AND provider_subtype IS NULL)
    ),
    CONSTRAINT chk_org_verification_status CHECK (verification_status IN ('PENDING', 'VERIFIED', 'REJECTED')),
    CONSTRAINT chk_org_ngo_radius CHECK (service_radius_km IS NULL OR service_radius_km > 0),
    CONSTRAINT chk_org_ngo_capacity CHECK (beneficiary_capacity IS NULL OR beneficiary_capacity > 0)
);

CREATE UNIQUE INDEX uq_org_reg_permit
    ON organizations (registration_or_permit_number)
    WHERE registration_or_permit_number IS NOT NULL AND deleted_at IS NULL;

CREATE INDEX idx_org_type_city_verif
    ON organizations (organization_type, city, verification_status)
    WHERE deleted_at IS NULL;

-- 3. ORGANIZATION MEMBERS (M:N users <-> organizations)
CREATE TABLE organization_members (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id UUID NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    member_role VARCHAR(30) NOT NULL DEFAULT 'STAFF',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMPTZ NULL,
    CONSTRAINT chk_org_member_role CHECK (member_role IN ('OWNER', 'ADMIN', 'COORDINATOR', 'STAFF'))
);

CREATE UNIQUE INDEX uq_org_member_active
    ON organization_members (organization_id, user_id)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_org_members_user
    ON organization_members (user_id)
    WHERE deleted_at IS NULL AND is_active = TRUE;

-- 4. VOLUNTEER PROFILES (1:1 for VOLUNTEER users)
CREATE TABLE volunteer_profiles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    city VARCHAR(100) NOT NULL,
    pincode VARCHAR(20) NOT NULL,
    latitude DECIMAL(9,6) NULL,
    longitude DECIMAL(9,6) NULL,
    vehicle_type VARCHAR(30) NOT NULL,
    max_capacity_kg DECIMAL(6,2) NOT NULL DEFAULT 10.00,
    availability_status VARCHAR(20) NOT NULL DEFAULT 'OFFLINE',
    verification_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    completed_deliveries_count INT NOT NULL DEFAULT 0,
    verified_by_admin_id UUID NULL REFERENCES users(id) ON DELETE RESTRICT,
    verified_at TIMESTAMPTZ NULL,
    rejection_reason TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMPTZ NULL,
    CONSTRAINT uq_volunteer_user UNIQUE (user_id),
    CONSTRAINT chk_vol_vehicle_type CHECK (vehicle_type IN ('ON_FOOT', 'BICYCLE', 'TWO_WHEELER', 'CAR', 'VAN')),
    CONSTRAINT chk_vol_availability CHECK (availability_status IN ('AVAILABLE', 'BUSY', 'OFFLINE')),
    CONSTRAINT chk_vol_verification CHECK (verification_status IN ('PENDING', 'VERIFIED', 'REJECTED')),
    CONSTRAINT chk_vol_capacity_pos CHECK (max_capacity_kg > 0),
    CONSTRAINT chk_vol_completed_nonneg CHECK (completed_deliveries_count >= 0)
);

-- 5. DONATIONS
CREATE TABLE donations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    provider_org_id UUID NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    created_by_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    title VARCHAR(150) NOT NULL,
    description TEXT NULL,
    food_category VARCHAR(30) NOT NULL,
    dietary_type VARCHAR(20) NOT NULL,
    total_quantity INT NOT NULL,
    available_quantity INT NOT NULL,
    quantity_unit VARCHAR(20) NOT NULL,
    prepared_at TIMESTAMPTZ NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    pickup_window_start TIMESTAMPTZ NOT NULL,
    pickup_window_end TIMESTAMPTZ NOT NULL,
    pickup_address TEXT NOT NULL,
    city VARCHAR(100) NOT NULL,
    latitude DECIMAL(9,6) NULL,
    longitude DECIMAL(9,6) NULL,
    storage_instructions VARCHAR(255) NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    archived_at TIMESTAMPTZ NULL,
    deleted_at TIMESTAMPTZ NULL,
    CONSTRAINT chk_donations_food_category CHECK (
        food_category IN ('COOKED_MEALS', 'BAKERY', 'RAW_INGREDIENTS', 'PACKAGED_FOOD', 'DAIRY_PRODUCE', 'BEVERAGES')
    ),
    CONSTRAINT chk_donations_dietary_type CHECK (dietary_type IN ('VEG', 'NON_VEG', 'VEGAN', 'MIXED')),
    CONSTRAINT chk_donations_quantity_unit CHECK (quantity_unit IN ('SERVINGS', 'KG', 'BOXES', 'PACKETS')),
    CONSTRAINT chk_donations_status CHECK (
        status IN ('OPEN', 'PARTIALLY_CLAIMED', 'FULLY_CLAIMED', 'IN_TRANSIT', 'COMPLETED', 'EXPIRED', 'CANCELLED')
    ),
    CONSTRAINT chk_donations_total_qty_pos CHECK (total_quantity > 0),
    CONSTRAINT chk_donations_avail_qty_bounds CHECK (available_quantity >= 0 AND available_quantity <= total_quantity),
    CONSTRAINT chk_donations_pickup_window CHECK (pickup_window_end > pickup_window_start),
    CONSTRAINT chk_donations_expiry_after_pickup CHECK (pickup_window_end <= expires_at),
    CONSTRAINT chk_donations_prepared_before_expiry CHECK (prepared_at IS NULL OR prepared_at < expires_at)
);

CREATE INDEX idx_donations_discovery
    ON donations (status, city, expires_at)
    WHERE deleted_at IS NULL AND archived_at IS NULL;

CREATE INDEX idx_donations_provider
    ON donations (provider_org_id, created_at DESC)
    WHERE deleted_at IS NULL;

CREATE INDEX idx_donations_expiry_job
    ON donations (expires_at)
    WHERE status IN ('OPEN', 'PARTIALLY_CLAIMED', 'FULLY_CLAIMED');

-- 6. CLAIMS
CREATE TABLE claims (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    donation_id UUID NOT NULL REFERENCES donations(id) ON DELETE RESTRICT,
    ngo_org_id UUID NOT NULL REFERENCES organizations(id) ON DELETE RESTRICT,
    claimed_by_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    claimed_quantity INT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'CLAIMED',
    notes TEXT NULL,
    claimed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    cancelled_at TIMESTAMPTZ NULL,
    cancellation_reason VARCHAR(255) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_claims_qty_pos CHECK (claimed_quantity > 0),
    CONSTRAINT chk_claims_status CHECK (
        status IN ('CLAIMED', 'VOLUNTEER_ASSIGNED', 'PICKED_UP', 'DELIVERED', 'VERIFIED', 'CANCELLED', 'EXPIRED')
    )
);

CREATE INDEX idx_claims_donation ON claims (donation_id, status);
CREATE INDEX idx_claims_ngo ON claims (ngo_org_id, status, created_at DESC);

-- 7. VOLUNTEER ASSIGNMENTS
CREATE TABLE volunteer_assignments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    claim_id UUID NOT NULL REFERENCES claims(id) ON DELETE RESTRICT,
    volunteer_user_id UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    assigned_by_user_id UUID NULL REFERENCES users(id) ON DELETE RESTRICT,
    assignment_mode VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ASSIGNED',
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    accepted_at TIMESTAMPTZ NULL,
    released_at TIMESTAMPTZ NULL,
    release_reason VARCHAR(255) NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_assign_mode CHECK (assignment_mode IN ('SELF_ACCEPTED', 'NGO_ASSIGNED', 'ADMIN_ASSIGNED')),
    CONSTRAINT chk_assign_status CHECK (
        status IN ('ASSIGNED', 'ACCEPTED', 'IN_PROGRESS', 'COMPLETED', 'RELEASED', 'CANCELLED')
    )
);

CREATE UNIQUE INDEX uq_one_active_assignment_per_claim
    ON volunteer_assignments (claim_id)
    WHERE status IN ('ASSIGNED', 'ACCEPTED', 'IN_PROGRESS');

CREATE INDEX idx_assignments_volunteer ON volunteer_assignments (volunteer_user_id, status);

-- 8. DELIVERIES
CREATE TABLE deliveries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    claim_id UUID NOT NULL REFERENCES claims(id) ON DELETE RESTRICT,
    active_assignment_id UUID NULL REFERENCES volunteer_assignments(id) ON DELETE RESTRICT,
    volunteer_user_id UUID NULL REFERENCES users(id) ON DELETE RESTRICT,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING_ASSIGNMENT',
    pickup_otp VARCHAR(6) NULL,
    delivery_otp VARCHAR(6) NULL,
    pickup_otp_attempts INT NOT NULL DEFAULT 0,
    delivery_otp_attempts INT NOT NULL DEFAULT 0,
    picked_up_at TIMESTAMPTZ NULL,
    delivered_at TIMESTAMPTZ NULL,
    verified_at TIMESTAMPTZ NULL,
    verified_by_user_id UUID NULL REFERENCES users(id) ON DELETE RESTRICT,
    pickup_notes TEXT NULL,
    delivery_notes TEXT NULL,
    failure_reason VARCHAR(255) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_deliveries_claim UNIQUE (claim_id),
    CONSTRAINT chk_deliveries_status CHECK (
        status IN ('PENDING_ASSIGNMENT', 'ASSIGNED', 'PICKED_UP', 'IN_TRANSIT', 'DELIVERED', 'VERIFIED', 'FAILED', 'CANCELLED')
    ),
    CONSTRAINT chk_deliveries_pickup_otp_attempts CHECK (pickup_otp_attempts >= 0 AND pickup_otp_attempts <= 5),
    CONSTRAINT chk_deliveries_delivery_otp_attempts CHECK (delivery_otp_attempts >= 0 AND delivery_otp_attempts <= 5)
);

CREATE UNIQUE INDEX uq_deliveries_active_assignment
    ON deliveries (active_assignment_id)
    WHERE active_assignment_id IS NOT NULL;

CREATE INDEX idx_deliveries_open
    ON deliveries (status, created_at)
    WHERE status = 'PENDING_ASSIGNMENT';

CREATE INDEX idx_deliveries_volunteer ON deliveries (volunteer_user_id, status);

-- 9. NOTIFICATIONS
CREATE TABLE notifications (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type VARCHAR(40) NOT NULL,
    title VARCHAR(150) NOT NULL,
    message TEXT NOT NULL,
    reference_type VARCHAR(30) NULL,
    reference_id UUID NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    deleted_at TIMESTAMPTZ NULL
);

CREATE INDEX idx_notifications_unread
    ON notifications (user_id, is_read, created_at DESC)
    WHERE deleted_at IS NULL;

-- 10. REFRESH TOKENS
CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_refresh_token_hash UNIQUE (token_hash)
);

-- 11. WORKFLOW AUDIT LOGS (IMMUTABLE)
CREATE TABLE workflow_audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    entity_type VARCHAR(30) NOT NULL,
    entity_id UUID NOT NULL,
    previous_status VARCHAR(30) NULL,
    new_status VARCHAR(30) NOT NULL,
    actor_user_id UUID NULL REFERENCES users(id) ON DELETE RESTRICT,
    remarks TEXT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_entity ON workflow_audit_logs (entity_type, entity_id, created_at);
