package com.mealrelay.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class FlywayMigrationScriptTest {

    @Test
    void initialMigrationShouldDefineAllTablesConstraintsAndIndexes() throws IOException {
        ClassPathResource migration = new ClassPathResource("db/migration/V1__init_schema.sql");
        assertThat(migration.exists()).isTrue();

        String sql = migration.getContentAsString(StandardCharsets.UTF_8);

        assertThat(sql).contains(
                "CREATE TABLE users",
                "CREATE TABLE organizations",
                "CREATE TABLE organization_members",
                "CREATE TABLE volunteer_profiles",
                "CREATE TABLE donations",
                "CREATE TABLE claims",
                "CREATE TABLE volunteer_assignments",
                "CREATE TABLE deliveries",
                "CREATE TABLE notifications",
                "CREATE TABLE refresh_tokens",
                "CREATE TABLE workflow_audit_logs"
        );
        assertThat(sql).contains("id UUID PRIMARY KEY DEFAULT gen_random_uuid()");
        assertThat(sql).contains("chk_donations_avail_qty_bounds");
        assertThat(sql).contains("uq_one_active_assignment_per_claim");
        assertThat(sql).contains("uq_deliveries_claim");

        ClassPathResource v2 = new ClassPathResource("db/migration/V2__update_donations_schema.sql");
        assertThat(v2.exists()).isTrue();
        String v2Sql = v2.getContentAsString(StandardCharsets.UTF_8);
        assertThat(v2Sql).contains("food_name", "expiry_at", "pickup_deadline", "state", "image_url", "COOKED_MEAL", "AVAILABLE");

        ClassPathResource v3 = new ClassPathResource("db/migration/V3__claim_approval_policy.sql");
        assertThat(v3.exists()).isTrue();
        assertThat(v3.getContentAsString(StandardCharsets.UTF_8))
                .contains("approval_policy", "PROVIDER_APPROVAL_REQUIRED", "PENDING_APPROVAL", "REJECTED");

        ClassPathResource v4 = new ClassPathResource("db/migration/V4__delivery_otp_security.sql");
        assertThat(v4.exists()).isTrue();
        assertThat(v4.getContentAsString(StandardCharsets.UTF_8))
                .contains("pickup_otp_hash", "delivery_otp_hash", "pickup_otp_expires_at", "delivery_otp_expires_at");
    }
}
