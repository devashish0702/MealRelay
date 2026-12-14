package com.mealrelay.organization.repository;

import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.organization.enums.OrganizationType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Persistence repository for {@link Organization} entities.
 */
public interface OrganizationRepository extends JpaRepository<Organization, UUID> {

    Optional<Organization> findByIdAndDeletedAtIsNull(UUID id);

    @Query("""
            SELECT CASE WHEN COUNT(o) > 0 THEN true ELSE false END
            FROM Organization o
            WHERE o.registrationOrPermitNumber = :registrationOrPermitNumber
              AND o.deletedAt IS NULL
            """)
    boolean existsByRegistrationOrPermitNumberAndDeletedAtIsNull(
            @Param("registrationOrPermitNumber") String registrationOrPermitNumber
    );

    Page<Organization> findByVerificationStatusAndDeletedAtIsNull(
            VerificationStatus verificationStatus,
            Pageable pageable
    );

    Page<Organization> findByOrganizationTypeAndCityIgnoreCaseAndVerificationStatusAndDeletedAtIsNull(
            OrganizationType organizationType,
            String city,
            VerificationStatus verificationStatus,
            Pageable pageable
    );

    @Query("""
            SELECT o FROM Organization o
            WHERE o.deletedAt IS NULL
              AND (:organizationType IS NULL OR o.organizationType = :organizationType)
              AND (:verificationStatus IS NULL OR o.verificationStatus = :verificationStatus)
              AND (:city IS NULL OR LOWER(o.city) = LOWER(:city))
            """)
    Page<Organization> findForAdmin(
            @Param("organizationType") OrganizationType organizationType,
            @Param("verificationStatus") VerificationStatus verificationStatus,
            @Param("city") String city,
            Pageable pageable
    );

    long countByDeletedAtIsNull();

    long countByVerificationStatusAndDeletedAtIsNull(VerificationStatus verificationStatus);
}
