package com.mealrelay.admin.service;

import com.mealrelay.admin.dto.VerificationDecisionResponse;
import com.mealrelay.admin.enums.VerificationTargetType;
import com.mealrelay.common.dto.PageResponse;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.common.exception.BusinessRuleException;
import com.mealrelay.organization.dto.OrganizationResponse;
import com.mealrelay.organization.repository.OrganizationRepository;
import com.mealrelay.organization.service.OrganizationService;
import com.mealrelay.volunteer.dto.VolunteerProfileResponse;
import com.mealrelay.volunteer.repository.VolunteerProfileRepository;
import com.mealrelay.volunteer.service.VolunteerProfileService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin service for reviewing and deciding pending organization and volunteer verifications.
 */
@Service
@RequiredArgsConstructor
public class AdminVerificationService {

    private final OrganizationRepository organizationRepository;
    private final OrganizationService organizationService;
    private final VolunteerProfileRepository volunteerProfileRepository;
    private final VolunteerProfileService volunteerProfileService;

    @Transactional(readOnly = true)
    public PageResponse<OrganizationResponse> getPendingOrganizations(Pageable pageable) {
        Page<OrganizationResponse> page = organizationRepository
                .findByVerificationStatusAndDeletedAtIsNull(VerificationStatus.PENDING, pageable)
                .map(OrganizationResponse::from);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public PageResponse<VolunteerProfileResponse> getPendingVolunteers(Pageable pageable) {
        Page<VolunteerProfileResponse> page = volunteerProfileRepository
                .findByVerificationStatusAndDeletedAtIsNull(VerificationStatus.PENDING, pageable)
                .map(VolunteerProfileResponse::from);
        return PageResponse.from(page);
    }

    @Transactional
    public VerificationDecisionResponse approve(
            VerificationTargetType targetType,
            UUID targetId,
            UUID adminUserId
    ) {
        if (targetType == VerificationTargetType.ORGANIZATION) {
            OrganizationResponse org = organizationService.verifyOrganization(targetId, adminUserId);
            return new VerificationDecisionResponse(
                    VerificationTargetType.ORGANIZATION,
                    org.id(),
                    org.verificationStatus(),
                    org.verifiedAt()
            );
        }
        if (targetType == VerificationTargetType.VOLUNTEER) {
            VolunteerProfileResponse volunteer = volunteerProfileService.verifyVolunteer(targetId, adminUserId);
            return new VerificationDecisionResponse(
                    VerificationTargetType.VOLUNTEER,
                    volunteer.id(),
                    volunteer.verificationStatus(),
                    volunteer.verifiedAt()
            );
        }
        throw new BusinessRuleException("Unsupported verification target type: " + targetType);
    }

    @Transactional
    public VerificationDecisionResponse reject(
            VerificationTargetType targetType,
            UUID targetId,
            UUID adminUserId,
            String reason
    ) {
        if (targetType == VerificationTargetType.ORGANIZATION) {
            OrganizationResponse org = organizationService.rejectOrganization(targetId, adminUserId, reason);
            return new VerificationDecisionResponse(
                    VerificationTargetType.ORGANIZATION,
                    org.id(),
                    org.verificationStatus(),
                    org.verifiedAt()
            );
        }
        if (targetType == VerificationTargetType.VOLUNTEER) {
            VolunteerProfileResponse volunteer = volunteerProfileService.rejectVolunteer(targetId, adminUserId, reason);
            return new VerificationDecisionResponse(
                    VerificationTargetType.VOLUNTEER,
                    volunteer.id(),
                    volunteer.verificationStatus(),
                    volunteer.verifiedAt()
            );
        }
        throw new BusinessRuleException("Unsupported verification target type: " + targetType);
    }
}
