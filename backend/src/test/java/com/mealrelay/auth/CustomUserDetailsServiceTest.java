package com.mealrelay.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.mealrelay.auth.service.CustomUserDetailsService;
import com.mealrelay.user.entity.User;
import com.mealrelay.user.enums.AccountStatus;
import com.mealrelay.user.enums.UserRole;
import com.mealrelay.user.repository.UserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomUserDetailsService customUserDetailsService;

    @Test
    void shouldLoadActiveUserWithRoleAuthority() {
        User user = User.builder()
                .id(UUID.randomUUID())
                .email("ngo@shelter.test")
                .passwordHash("$2a$10$encoded")
                .fullName("Shelter Lead")
                .phone("+91-9876543210")
                .role(UserRole.NGO)
                .accountStatus(AccountStatus.ACTIVE)
                .build();

        when(userRepository.findByEmailIgnoreCaseAndDeletedAtIsNull("ngo@shelter.test"))
                .thenReturn(Optional.of(user));

        UserDetails details = customUserDetailsService.loadUserByUsername("ngo@shelter.test");
        assertThat(details.getUsername()).isEqualTo("ngo@shelter.test");
        assertThat(details.isEnabled()).isTrue();
        assertThat(details.isAccountNonLocked()).isTrue();
        assertThat(details.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_NGO");
    }

    @Test
    void shouldDisableAndLockSuspendedUser() {
        User suspended = User.builder()
                .id(UUID.randomUUID())
                .email("suspended@test.com")
                .passwordHash("$2a$10$encoded")
                .fullName("Suspended User")
                .phone("+91-9876543210")
                .role(UserRole.PROVIDER)
                .accountStatus(AccountStatus.SUSPENDED)
                .build();

        when(userRepository.findByEmailIgnoreCaseAndDeletedAtIsNull("suspended@test.com"))
                .thenReturn(Optional.of(suspended));

        UserDetails details = customUserDetailsService.loadUserByUsername("suspended@test.com");
        assertThat(details.isEnabled()).isFalse();
        assertThat(details.isAccountNonLocked()).isFalse();
    }

    @Test
    void shouldThrowUsernameNotFoundForMissingEmail() {
        when(userRepository.findByEmailIgnoreCaseAndDeletedAtIsNull("missing@test.com"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> customUserDetailsService.loadUserByUsername("missing@test.com"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
