package com.mealrelay.volunteer.repository;

import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.volunteer.entity.VolunteerProfile;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import jakarta.persistence.LockModeType;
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
 * Persistence repository for {@link VolunteerProfile} entities.
 */
public interface VolunteerProfileRepository extends JpaRepository<VolunteerProfile, UUID> {

    @EntityGraph(attributePaths = {"user"})
    Optional<VolunteerProfile> findByIdAndDeletedAtIsNull(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT vp FROM VolunteerProfile vp WHERE vp.user.id = :userId AND vp.deletedAt IS NULL")
    Optional<VolunteerProfile> findByUserIdForUpdate(@Param("userId") UUID userId);

    @EntityGraph(attributePaths = {"user"})
    Optional<VolunteerProfile> findByUserIdAndDeletedAtIsNull(UUID userId);

    @EntityGraph(attributePaths = {"user"})
    List<VolunteerProfile> findByCityIgnoreCaseAndAvailabilityStatusAndVerificationStatusAndDeletedAtIsNull(
            String city,
            AvailabilityStatus availabilityStatus,
            VerificationStatus verificationStatus
    );

    @EntityGraph(attributePaths = {"user"})
    Page<VolunteerProfile> findByVerificationStatusAndDeletedAtIsNull(
            VerificationStatus verificationStatus,
            Pageable pageable
    );

    long countByVerificationStatusAndDeletedAtIsNull(VerificationStatus verificationStatus);

    long countByVerificationStatusAndAvailabilityStatusAndDeletedAtIsNull(
            VerificationStatus verificationStatus,
            AvailabilityStatus availabilityStatus
    );
}
