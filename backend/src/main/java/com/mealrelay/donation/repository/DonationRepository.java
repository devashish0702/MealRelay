package com.mealrelay.donation.repository;

import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.DonationStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence repository for {@link Donation} supporting dynamic filtering, pagination, and locking.
 */
public interface DonationRepository extends JpaRepository<Donation, UUID>, JpaSpecificationExecutor<Donation> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM Donation d WHERE d.id = :id AND d.deletedAt IS NULL")
    Optional<Donation> findByIdForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"providerOrg", "createdByUser"})
    Optional<Donation> findWithDetailsByIdAndDeletedAtIsNull(UUID id);

    @Override
    @EntityGraph(attributePaths = {"providerOrg"})
    Page<Donation> findAll(Specification<Donation> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"providerOrg"})
    Page<Donation> findByProviderOrgIdInAndDeletedAtIsNull(
            Collection<UUID> providerOrgIds,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"providerOrg"})
    Page<Donation> findByProviderOrgIdInAndStatusAndDeletedAtIsNull(
            Collection<UUID> providerOrgIds,
            DonationStatus status,
            Pageable pageable
    );

    @Query("""
            SELECT d FROM Donation d
            WHERE d.deletedAt IS NULL
              AND d.status IN :statuses
              AND d.expiryAt <= :now
            """)
    List<Donation> findExpiredActiveDonations(
            @Param("statuses") Collection<DonationStatus> statuses,
            @Param("now") Instant now
    );

    long countByDeletedAtIsNull();

    long countByStatusAndDeletedAtIsNull(DonationStatus status);

    long countByStatusInAndDeletedAtIsNull(Collection<DonationStatus> statuses);

    @Query("SELECT COALESCE(SUM(d.totalQuantity), 0) FROM Donation d WHERE d.deletedAt IS NULL")
    long sumTotalQuantity();
}
