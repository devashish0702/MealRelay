package com.mealrelay.delivery.repository;

import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence repository for {@link Delivery} with fetch graphs to avoid N+1 queries.
 */
public interface DeliveryRepository extends JpaRepository<Delivery, UUID> {

    @EntityGraph(attributePaths = {
            "claim",
            "claim.donation",
            "claim.donation.providerOrg",
            "claim.ngoOrg",
            "volunteerUser",
            "activeAssignment"
    })
    Optional<Delivery> findWithDetailsById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Delivery d WHERE d.id = :id")
    Optional<Delivery> findByIdForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"claim", "volunteerUser"})
    Optional<Delivery> findByClaimId(UUID claimId);

    @EntityGraph(attributePaths = {"claim", "claim.donation", "claim.donation.providerOrg", "claim.ngoOrg"})
    @Query("""
            SELECT d FROM Delivery d
            WHERE d.status = :deliveryStatus
              AND d.claim.status = :claimStatus
              AND d.claim.donation.deletedAt IS NULL
              AND d.claim.donation.expiryAt > :now
              AND (:city IS NULL OR LOWER(d.claim.donation.city) = LOWER(:city))
            ORDER BY d.claim.donation.expiryAt ASC, d.createdAt ASC
            """)
    Page<Delivery> findOpenTasks(
            @Param("deliveryStatus") DeliveryStatus deliveryStatus,
            @Param("claimStatus") ClaimStatus claimStatus,
            @Param("now") Instant now,
            @Param("city") String city,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"claim", "claim.donation", "claim.donation.providerOrg", "claim.ngoOrg"})
    Page<Delivery> findByVolunteerUserIdOrderByCreatedAtDesc(UUID volunteerUserId, Pageable pageable);

    @EntityGraph(attributePaths = {"claim", "claim.donation", "claim.donation.providerOrg", "claim.ngoOrg"})
    Page<Delivery> findByVolunteerUserIdAndStatusInOrderByCreatedAtDesc(
            UUID volunteerUserId,
            List<DeliveryStatus> statuses,
            Pageable pageable
    );

    long countByStatus(DeliveryStatus status);
}
