package com.mealrelay.donation.repository;

import com.mealrelay.donation.entity.Donation;
import com.mealrelay.donation.enums.DietaryType;
import com.mealrelay.donation.enums.DonationStatus;
import com.mealrelay.donation.enums.FoodCategory;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/**
 * Dynamic JPA Criteria specifications for searching and filtering donations.
 */
public final class DonationSpecification {

    private DonationSpecification() {
    }

    public static Specification<Donation> filterDonations(
            Collection<DonationStatus> statuses,
            Instant activeAfter,
            String city,
            String state,
            FoodCategory foodCategory,
            DietaryType dietaryType,
            Integer minQuantity,
            String search
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isNull(root.get("deletedAt")));
            predicates.add(cb.isNull(root.get("archivedAt")));

            if (statuses != null && !statuses.isEmpty()) {
                predicates.add(root.get("status").in(statuses));
            }
            if (activeAfter != null) {
                predicates.add(cb.greaterThan(root.get("expiryAt"), activeAfter));
            }
            if (city != null && !city.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("city")), city.trim().toLowerCase(Locale.ROOT)));
            }
            if (state != null && !state.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("state")), state.trim().toLowerCase(Locale.ROOT)));
            }
            if (foodCategory != null) {
                predicates.add(cb.equal(root.get("foodCategory"), foodCategory));
            }
            if (dietaryType != null) {
                predicates.add(cb.equal(root.get("dietaryType"), dietaryType));
            }
            if (minQuantity != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("availableQuantity"), minQuantity));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("foodName")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern)
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
