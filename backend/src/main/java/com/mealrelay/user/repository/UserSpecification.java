package com.mealrelay.user.repository;

import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/**
 * Dynamic JPA Criteria specifications for administrative user queries.
 */
public final class UserSpecification {

    private UserSpecification() {
    }

    public static Specification<User> filterUsers(
            UserRole role,
            AccountStatus accountStatus,
            String search
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isNull(root.get("deletedAt")));

            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (accountStatus != null) {
                predicates.add(cb.equal(root.get("accountStatus"), accountStatus));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("email")), pattern),
                        cb.like(cb.lower(root.get("fullName")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
