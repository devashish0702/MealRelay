package com.mealrelay.organization.dto;

import com.mealrelay.organization.entity.OrganizationMember;
import com.mealrelay.organization.enums.MemberRole;
import java.time.Instant;

/**
 * Summary of an organization where the authenticated user holds an active membership.
 */
public record MyOrganizationResponse(
        OrganizationResponse organization,
        MemberRole memberRole,
        Instant joinedAt
) {

    public static MyOrganizationResponse from(OrganizationMember member) {
        return new MyOrganizationResponse(
                OrganizationResponse.from(member.getOrganization()),
                member.getMemberRole(),
                member.getJoinedAt()
        );
    }
}
