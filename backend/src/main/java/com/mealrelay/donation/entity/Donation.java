package com.mealrelay.donation.entity;

import com.mealrelay.common.entity.BaseAuditEntity;
import com.mealrelay.donation.enums.ClaimApprovalPolicy;
import com.mealrelay.donation.enums.DietaryType;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.enums.FoodCategory;
import com.mealrelay.donation.enums.QuantityUnit;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Surplus food donation entity mapped to {@code donations}.
 */
@Entity
@Table(
        name = "donations",
        indexes = {
                @Index(name = "idx_donations_discovery", columnList = "status, city, state, expiry_at"),
                @Index(name = "idx_donations_provider", columnList = "provider_org_id, created_at"),
                @Index(name = "idx_donations_expiry_job", columnList = "expiry_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Donation extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "provider_org_id", nullable = false)
    private Organization providerOrg;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdByUser;

    @Column(name = "food_name", nullable = false, length = 150)
    private String foodName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "food_category", nullable = false, length = 30)
    private FoodCategory foodCategory;

    @Enumerated(EnumType.STRING)
    @Column(name = "dietary_type", nullable = false, length = 20)
    @Builder.Default
    private DietaryType dietaryType = DietaryType.MIXED;

    @Column(name = "total_quantity", nullable = false)
    private Integer totalQuantity;

    @Column(name = "available_quantity", nullable = false)
    private Integer availableQuantity;

    @Enumerated(EnumType.STRING)
    @Column(name = "quantity_unit", nullable = false, length = 20)
    private QuantityUnit quantityUnit;

    @Column(name = "prepared_at")
    private Instant preparedAt;

    @Column(name = "expiry_at", nullable = false)
    private Instant expiryAt;

    @Column(name = "pickup_deadline", nullable = false)
    private Instant pickupDeadline;

    @Column(name = "pickup_address", nullable = false, columnDefinition = "TEXT")
    private String pickupAddress;

    @Column(name = "city", nullable = false, length = 100)
    private String city;

    @Column(name = "state", nullable = false, length = 100)
    private String state;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(name = "latitude", precision = 9, scale = 6)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 9, scale = 6)
    private BigDecimal longitude;

    @Column(name = "storage_instructions", length = 255)
    private String storageInstructions;

    @Column(name = "food_safety_accepted", nullable = false)
    @Builder.Default
    private boolean foodSafetyAccepted = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "approval_policy", nullable = false, length = 35)
    @Builder.Default
    private ClaimApprovalPolicy approvalPolicy = ClaimApprovalPolicy.AUTO_APPROVE;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private DonationStatus status = DonationStatus.AVAILABLE;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;
}
