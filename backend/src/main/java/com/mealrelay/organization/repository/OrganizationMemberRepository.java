package com.mealrelay.organization.repository;

import com.mealrelay.organization.entity.OrganizationMember;
import com.mealrelay.organization.enums.MemberRole;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Persistence repository for {@link OrganizationMember} with fetch graphs to avoid N+1 queries.
 */
public interface OrganizationMemberRepository extends JpaRepository<OrganizationMember, UUID> {

    @EntityGraph(attributePaths = {"organization"})
    List<OrganizationMember> findByUserIdAndActiveTrueAndDeletedAtIsNull(UUID userId);

    @EntityGraph(attributePaths = {"user"})
    List<OrganizationMember> findByOrganizationIdAndDeletedAtIsNull(UUID organizationId);

    @EntityGraph(attributePaths = {"organization", "user"})
    Optional<OrganizationMember> findByOrganizationIdAndUserIdAndActiveTrueAndDeletedAtIsNull(
            UUID organizationId,
            UUID userId
    );

    long countByOrganizationIdAndMemberRoleAndActiveTrueAndDeletedAtIsNull(
            UUID organizationId,
            MemberRole memberRole
    );
}
