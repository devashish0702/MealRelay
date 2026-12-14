package com.mealrelay.organization.dto;

import com.mealrelay.organization.entity.OrganizationMember;
import com.mealrelay.organization.enums.MemberRole;
import java.time.Instant;
import java.util.UUID;

/**
 * DTO representing an active staff membership within an organization.
 */
public record OrganizationMemberResponse(
        UUID memberId,
        UUID userId,
        String fullName,
        String email,
        String phone,
        MemberRole memberRole,
        boolean active,
        Instant joinedAt
) {

    public static OrganizationMemberResponse from(OrganizationMember member) {
        return new OrganizationMemberResponse(
                member.getId(),
                member.getUser().getId(),
                member.getUser().getFullName(),
                member.getUser().getEmail(),
                member.getUser().getPhone(),
                member.getMemberRole(),
                member.isActive(),
                member.getJoinedAt()
        );
    }
}
