package com.mealrelay.delivery.entity;

import com.mealrelay.claim.entity.Claim;
import com.mealrelay.common.entity.BaseAuditEntity;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.user.entity.User;
import com.mealrelay.volunteer.entity.VolunteerAssignment;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 1-to-1 physical delivery & OTP verification entity mapped to {@code deliveries}.
 */
@Entity
@Table(
        name = "deliveries",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_deliveries_claim", columnNames = "claim_id")
        },
        indexes = {
                @Index(name = "idx_deliveries_open", columnList = "status, created_at"),
                @Index(name = "idx_deliveries_volunteer", columnList = "volunteer_user_id, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Delivery extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claim_id", nullable = false)
    private Claim claim;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "active_assignment_id")
    private VolunteerAssignment activeAssignment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "volunteer_user_id")
    private User volunteerUser;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    @Builder.Default
    private DeliveryStatus status = DeliveryStatus.PENDING_ASSIGNMENT;

    @Column(name = "pickup_otp_hash", length = 255)
    private String pickupOtpHash;

    @Column(name = "delivery_otp_hash", length = 255)
    private String deliveryOtpHash;

    @Column(name = "pickup_otp_expires_at")
    private Instant pickupOtpExpiresAt;

    @Column(name = "delivery_otp_expires_at")
    private Instant deliveryOtpExpiresAt;

    @Column(name = "pickup_otp_attempts", nullable = false)
    @Builder.Default
    private Integer pickupOtpAttempts = 0;

    @Column(name = "delivery_otp_attempts", nullable = false)
    @Builder.Default
    private Integer deliveryOtpAttempts = 0;

    @Column(name = "picked_up_at")
    private Instant pickedUpAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by_user_id")
    private User verifiedByUser;

    @Column(name = "pickup_notes", columnDefinition = "TEXT")
    private String pickupNotes;

    @Column(name = "delivery_notes", columnDefinition = "TEXT")
    private String deliveryNotes;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
