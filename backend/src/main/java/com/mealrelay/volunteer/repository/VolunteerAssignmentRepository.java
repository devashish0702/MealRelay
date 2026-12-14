package com.mealrelay.volunteer.repository;

import com.mealrelay.volunteer.entity.VolunteerAssignment;
import com.mealrelay.volunteer.enums.AssignmentStatus;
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
 * Persistence repository for {@link VolunteerAssignment} entities.
 */
public interface VolunteerAssignmentRepository extends JpaRepository<VolunteerAssignment, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT va FROM VolunteerAssignment va WHERE va.id = :id")
    Optional<VolunteerAssignment> findByIdForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"claim", "claim.donation", "claim.donation.providerOrg", "claim.ngoOrg", "volunteerUser"})
    Optional<VolunteerAssignment> findWithDetailsById(UUID id);

    @EntityGraph(attributePaths = {"volunteerUser"})
    Optional<VolunteerAssignment> findByClaimIdAndStatusIn(UUID claimId, Collection<AssignmentStatus> statuses);

    boolean existsByVolunteerUserIdAndStatusIn(UUID volunteerUserId, Collection<AssignmentStatus> statuses);

    @EntityGraph(attributePaths = {"claim", "claim.donation", "claim.donation.providerOrg", "claim.ngoOrg"})
    List<VolunteerAssignment> findByVolunteerUserIdOrderByAssignedAtDesc(UUID volunteerUserId);

    @EntityGraph(attributePaths = {"claim", "claim.donation", "claim.donation.providerOrg", "claim.ngoOrg"})
    Page<VolunteerAssignment> findByVolunteerUserIdAndStatusInOrderByAssignedAtDesc(
            UUID volunteerUserId,
            Collection<AssignmentStatus> statuses,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"claim", "claim.donation", "claim.donation.providerOrg", "claim.ngoOrg"})
    Page<VolunteerAssignment> findByVolunteerUserIdOrderByAssignedAtDesc(UUID volunteerUserId, Pageable pageable);
}
