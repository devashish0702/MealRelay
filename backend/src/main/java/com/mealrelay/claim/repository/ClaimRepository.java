package com.mealrelay.claim.repository;

import com.mealrelay.claim.entity.Claim;
import com.mealrelay.claim.enums.ClaimStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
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
 * Persistence repository for {@link Claim} using fetch graphs and row locks for safe state transitions.
 */
public interface ClaimRepository extends JpaRepository<Claim, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Claim c WHERE c.id = :id")
    Optional<Claim> findByIdForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"donation", "donation.providerOrg", "ngoOrg", "claimedByUser"})
    Optional<Claim> findWithDetailsById(UUID id);

    @EntityGraph(attributePaths = {"donation", "donation.providerOrg", "ngoOrg"})
    Page<Claim> findByNgoOrgIdInOrderByCreatedAtDesc(Collection<UUID> ngoOrgIds, Pageable pageable);

    @EntityGraph(attributePaths = {"donation", "donation.providerOrg", "ngoOrg"})
    Page<Claim> findByNgoOrgIdInAndStatusOrderByCreatedAtDesc(
            Collection<UUID> ngoOrgIds,
            ClaimStatus status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"ngoOrg", "claimedByUser"})
    List<Claim> findByDonationId(UUID donationId);

    @EntityGraph(attributePaths = {"ngoOrg", "claimedByUser"})
    Page<Claim> findByDonationIdOrderByCreatedAtDesc(UUID donationId, Pageable pageable);

    boolean existsByDonationIdAndStatusIn(UUID donationId, Collection<ClaimStatus> statuses);

    boolean existsByDonationIdAndNgoOrgIdAndStatusIn(
            UUID donationId,
            UUID ngoOrgId,
            Collection<ClaimStatus> statuses
    );

    long countByDonationIdAndStatusNotIn(UUID donationId, Collection<ClaimStatus> terminalExcludedStatuses);

    @EntityGraph(attributePaths = {"donation", "donation.providerOrg", "ngoOrg", "claimedByUser"})
    @Query("""
            SELECT c FROM Claim c
            WHERE (:status IS NULL OR c.status = :status)
              AND (:donationId IS NULL OR c.donation.id = :donationId)
            """)
    Page<Claim> findForAdmin(
            @Param("status") ClaimStatus status,
            @Param("donationId") UUID donationId,
            Pageable pageable
    );

    long countByStatus(ClaimStatus status);

    @Query("SELECT COALESCE(SUM(c.claimedQuantity), 0) FROM Claim c WHERE c.status = :status")
    long sumClaimedQuantityByStatus(@Param("status") ClaimStatus status);
}
