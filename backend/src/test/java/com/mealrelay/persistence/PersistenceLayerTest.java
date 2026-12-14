package com.mealrelay.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mealrelay.auth.entity.RefreshToken;
import com.mealrelay.auth.repository.RefreshTokenRepository;
import com.mealrelay.claim.entity.Claim;
import com.mealrelay.claim.enums.ClaimStatus;
import com.mealrelay.claim.repository.ClaimRepository;
import com.mealrelay.common.enums.VerificationStatus;
import com.mealrelay.delivery.entity.Delivery;
import com.mealrelay.delivery.enums.DeliveryStatus;
import com.mealrelay.delivery.repository.DeliveryRepository;
import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.DietaryType;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.enums.FoodCategory;
import com.mealrelay.donation.enums.QuantityUnit;
import com.mealrelay.donation.repository.DonationRepository;
import com.mealrelay.donation.repository.DonationSpecification;
import com.mealrelay.notification.entity.Notification;
import com.mealrelay.notification.entity.WorkflowAuditLog;
import com.mealrelay.notification.repository.NotificationRepository;
import com.mealrelay.notification.repository.WorkflowAuditLogRepository;
import com.mealrelay.organization.entity.Organization;
import com.mealrelay.organization.entity.OrganizationMember;
import com.mealrelay.organization.enums.MemberRole;
import com.mealrelay.organization.enums.OrganizationType;
import com.mealrelay.organization.enums.ProviderSubtype;
import com.mealrelay.organization.repository.OrganizationMemberRepository;
import com.mealrelay.organization.repository.OrganizationRepository;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import com.mealrelay.volunteer.entity.VolunteerAssignment;
import com.mealrelay.volunteer.entity.VolunteerProfile;
import com.mealrelay.volunteer.enums.AssignmentMode;
import com.mealrelay.volunteer.enums.AssignmentStatus;
import com.mealrelay.volunteer.enums.AvailabilityStatus;
import com.mealrelay.volunteer.enums.VehicleType;
import com.mealrelay.volunteer.repository.VolunteerAssignmentRepository;
import com.mealrelay.volunteer.repository.VolunteerProfileRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class PersistenceLayerTest {

    @Autowired private EntityManager entityManager;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private OrganizationMemberRepository organizationMemberRepository;
    @Autowired private VolunteerProfileRepository volunteerProfileRepository;
    @Autowired private DonationRepository donationRepository;
    @Autowired private ClaimRepository claimRepository;
    @Autowired private VolunteerAssignmentRepository volunteerAssignmentRepository;
    @Autowired private DeliveryRepository deliveryRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private WorkflowAuditLogRepository workflowAuditLogRepository;

    @Test
    void shouldPersistFullDomainGraphWithUuidKeysAndFetchWithoutLazyErrors() {
        User providerUser = persistUser("provider@hotel.test", UserRole.PROVIDER);
        User ngoUserOne = persistUser("ngo1@shelter.test", UserRole.NGO);
        User ngoUserTwo = persistUser("ngo2@kitchen.test", UserRole.NGO);
        User volunteerUser = persistUser("vol@rider.test", UserRole.VOLUNTEER);

        Organization providerOrg = organizationRepository.save(Organization.builder()
                .name("Sunrise Hotel")
                .organizationType(OrganizationType.PROVIDER)
                .providerSubtype(ProviderSubtype.HOTEL)
                .registrationOrPermitNumber("FSSAI-101")
                .address("10 Main St")
                .city("Pune")
                .pincode("411001")
                .verificationStatus(VerificationStatus.VERIFIED)
                .build());

        Organization ngoOrgOne = persistNgo("Hope Shelter", "NGO-101");
        Organization ngoOrgTwo = persistNgo("Care Kitchen", "NGO-102");

        organizationMemberRepository.save(OrganizationMember.builder()
                .organization(providerOrg)
                .user(providerUser)
                .memberRole(MemberRole.OWNER)
                .build());
        organizationMemberRepository.save(OrganizationMember.builder()
                .organization(ngoOrgOne)
                .user(ngoUserOne)
                .memberRole(MemberRole.OWNER)
                .build());

        volunteerProfileRepository.save(VolunteerProfile.builder()
                .user(volunteerUser)
                .city("Pune")
                .pincode("411004")
                .vehicleType(VehicleType.TWO_WHEELER)
                .maxCapacityKg(new BigDecimal("20.00"))
                .availabilityStatus(AvailabilityStatus.AVAILABLE)
                .verificationStatus(VerificationStatus.VERIFIED)
                .build());

        Instant now = Instant.now();
        Donation donation = donationRepository.save(Donation.builder()
                .providerOrg(providerOrg)
                .createdByUser(providerUser)
                .foodName("Lunch Buffet Surplus")
                .foodCategory(FoodCategory.COOKED_MEAL)
                .dietaryType(DietaryType.VEG)
                .totalQuantity(100)
                .availableQuantity(100)
                .quantityUnit(QuantityUnit.SERVINGS)
                .preparedAt(now.minus(1, ChronoUnit.HOURS))
                .pickupDeadline(now.plus(3, ChronoUnit.HOURS))
                .expiryAt(now.plus(5, ChronoUnit.HOURS))
                .pickupAddress("10 Main St")
                .city("Pune")
                .state("Maharashtra")
                .foodSafetyAccepted(true)
                .status(DonationStatus.AVAILABLE)
                .build());

        // Multiple NGOs claim portions of the same donation
        Claim claimOne = claimRepository.save(Claim.builder()
                .donation(donation)
                .ngoOrg(ngoOrgOne)
                .claimedByUser(ngoUserOne)
                .claimedQuantity(60)
                .status(ClaimStatus.VOLUNTEER_ASSIGNED)
                .build());

        Claim claimTwo = claimRepository.save(Claim.builder()
                .donation(donation)
                .ngoOrg(ngoOrgTwo)
                .claimedByUser(ngoUserTwo)
                .claimedQuantity(40)
                .status(ClaimStatus.CLAIMED)
                .build());

        VolunteerAssignment assignment = volunteerAssignmentRepository.save(VolunteerAssignment.builder()
                .claim(claimOne)
                .volunteerUser(volunteerUser)
                .assignedByUser(volunteerUser)
                .assignmentMode(AssignmentMode.SELF_ACCEPTED)
                .status(AssignmentStatus.ACCEPTED)
                .acceptedAt(now)
                .build());

        Delivery delivery = deliveryRepository.save(Delivery.builder()
                .claim(claimOne)
                .activeAssignment(assignment)
                .volunteerUser(volunteerUser)
                .status(DeliveryStatus.ASSIGNED)
                .pickupOtpHash("$2a$10$hashedPickupOtpSample")
                .deliveryOtpHash("$2a$10$hashedDeliveryOtpSample")
                .build());

        notificationRepository.save(Notification.builder()
                .user(providerUser)
                .type("CLAIM_CREATED")
                .title("Claim Received")
                .message("60 servings claimed by Hope Shelter")
                .referenceType("CLAIM")
                .referenceId(claimOne.getId())
                .build());

        refreshTokenRepository.save(RefreshToken.builder()
                .user(providerUser)
                .tokenHash("sha256-sample-hash")
                .expiresAt(now.plus(7, ChronoUnit.DAYS))
                .build());

        workflowAuditLogRepository.save(WorkflowAuditLog.builder()
                .entityType("CLAIM")
                .entityId(claimOne.getId())
                .previousStatus("CLAIMED")
                .newStatus("VOLUNTEER_ASSIGNED")
                .actorUser(volunteerUser)
                .remarks("Accepted via open pool")
                .build());

        entityManager.flush();
        entityManager.clear();

        // Verify EntityGraph queries load associations cleanly without N+1 / LazyInitializationException
        Delivery fetchedDelivery = deliveryRepository.findWithDetailsById(delivery.getId()).orElseThrow();
        assertThat(fetchedDelivery.getId()).isNotNull();
        assertThat(fetchedDelivery.getClaim().getNgoOrg().getName()).isEqualTo("Hope Shelter");
        assertThat(fetchedDelivery.getClaim().getDonation().getProviderOrg().getName()).isEqualTo("Sunrise Hotel");
        assertThat(fetchedDelivery.getVolunteerUser().getEmail()).isEqualTo("vol@rider.test");

        List<Claim> donationClaims = claimRepository.findByDonationId(donation.getId());
        assertThat(donationClaims).hasSize(2);

        assertThat(donationRepository.findAll(
                DonationSpecification.filterDonations(
                        List.of(DonationStatus.AVAILABLE, DonationStatus.PARTIALLY_CLAIMED),
                        now,
                        "pune",
                        "maharashtra",
                        FoodCategory.COOKED_MEAL,
                        DietaryType.VEG,
                        50,
                        "buffet"
                ),
                PageRequest.of(0, 10)
        ).getTotalElements()).isEqualTo(1);

        assertThat(notificationRepository.countByUserIdAndReadFalseAndDeletedAtIsNull(providerUser.getId()))
                .isEqualTo(1L);
    }

    @Test
    void shouldEnforceOneToOneUniqueConstraintOnDeliveryClaim() {
        User providerUser = persistUser("prov2@hotel.test", UserRole.PROVIDER);
        User ngoUser = persistUser("ngo3@shelter.test", UserRole.NGO);

        Organization providerOrg = organizationRepository.save(Organization.builder()
                .name("Metro Canteen")
                .organizationType(OrganizationType.PROVIDER)
                .providerSubtype(ProviderSubtype.CANTEEN)
                .address("5 Park Ave")
                .city("Pune")
                .pincode("411002")
                .build());
        Organization ngoOrg = persistNgo("Bright Future NGO", "NGO-202");

        Instant now = Instant.now();
        Donation donation = donationRepository.save(Donation.builder()
                .providerOrg(providerOrg)
                .createdByUser(providerUser)
                .foodName("Bakery Trays")
                .foodCategory(FoodCategory.BAKERY)
                .dietaryType(DietaryType.VEG)
                .totalQuantity(20)
                .availableQuantity(20)
                .quantityUnit(QuantityUnit.BOXES)
                .pickupDeadline(now.plus(2, ChronoUnit.HOURS))
                .expiryAt(now.plus(4, ChronoUnit.HOURS))
                .pickupAddress("5 Park Ave")
                .city("Pune")
                .state("Maharashtra")
                .foodSafetyAccepted(true)
                .build());

        Claim claim = claimRepository.save(Claim.builder()
                .donation(donation)
                .ngoOrg(ngoOrg)
                .claimedByUser(ngoUser)
                .claimedQuantity(10)
                .build());

        deliveryRepository.saveAndFlush(Delivery.builder().claim(claim).build());
        assertThatThrownBy(() -> deliveryRepository.saveAndFlush(Delivery.builder().claim(claim).build()))
                .isInstanceOf(DataIntegrityViolationException.class);
        entityManager.clear();
    }

    @Test
    void shouldEnforceOneToOneUniqueConstraintOnVolunteerProfileUser() {
        User volunteerUser = persistUser("vol2@rider.test", UserRole.VOLUNTEER);

        volunteerProfileRepository.saveAndFlush(VolunteerProfile.builder()
                .user(volunteerUser)
                .city("Pune")
                .pincode("411001")
                .vehicleType(VehicleType.BICYCLE)
                .build());

        assertThatThrownBy(() -> volunteerProfileRepository.saveAndFlush(VolunteerProfile.builder()
                .user(volunteerUser)
                .city("Mumbai")
                .pincode("400001")
                .vehicleType(VehicleType.CAR)
                .build()))
                .isInstanceOf(DataIntegrityViolationException.class);
        entityManager.clear();
    }

    private User persistUser(String email, UserRole role) {
        return userRepository.save(User.builder()
                .email(email)
                .passwordHash("$2a$10$dummyhashedpassword")
                .fullName("Test User")
                .phone("+91-9999999999")
                .role(role)
                .build());
    }

    private Organization persistNgo(String name, String regNumber) {
        return organizationRepository.save(Organization.builder()
                .name(name)
                .organizationType(OrganizationType.NGO)
                .registrationOrPermitNumber(regNumber)
                .address("22 FC Road")
                .city("Pune")
                .pincode("411004")
                .serviceRadiusKm(15)
                .beneficiaryCapacity(150)
                .verificationStatus(VerificationStatus.VERIFIED)
                .build());
    }
}
