package com.mealrelay.common.security;

import com.mealrelay.common.exception.UnauthorizedException;
import com.mealrelay.user.enums.UserRole;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Helper for extracting authenticated user identity and role from Spring Security's {@link Jwt}.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static UUID getCurrentUserId() {
        Jwt jwt = getCurrentJwt();
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedException("Invalid subject claim in access token");
        }
    }

    public static String getCurrentUserEmail() {
        return getCurrentJwt().getClaimAsString("email");
    }

    public static UserRole getCurrentUserRole() {
        String role = getCurrentJwt().getClaimAsString("role");
        if (role == null) {
            throw new UnauthorizedException("Missing role claim in access token");
        }
        try {
            return UserRole.valueOf(role);
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedException("Invalid role claim in access token");
        }
    }

    private static Jwt getCurrentJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new UnauthorizedException("Authentication required");
        }
        return jwt;
    }
}
