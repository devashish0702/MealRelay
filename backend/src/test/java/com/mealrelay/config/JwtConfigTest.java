package com.mealrelay.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.mealrelay.user.repository.UserRepository;
import java.time.Instant;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

class JwtConfigTest {

    private final JwtConfig jwtConfig = new JwtConfig();

    @Test
    void shouldRejectBlankOrShortJwtSecret() {
        JwtProperties blankProps = new JwtProperties("", 900, 604800, "mealrelay");
        assertThatThrownBy(() -> jwtConfig.jwtSecretKey(blankProps))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");

        JwtProperties shortProps = new JwtProperties("too-short-secret", 900, 604800, "mealrelay");
        assertThatThrownBy(() -> jwtConfig.jwtSecretKey(shortProps))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void shouldEncodeDecodeAndMapRoleClaimWithoutCustomFilter() {
        JwtProperties props = new JwtProperties(
                "unit-test-secret-key-with-more-than-32-bytes",
                900,
                604800,
                "mealrelay-api"
        );
        SecretKey key = jwtConfig.jwtSecretKey(props);
        JwtEncoder encoder = jwtConfig.jwtEncoder(key);
        @SuppressWarnings("unchecked")
        ObjectProvider<UserRepository> emptyUserRepo = Mockito.mock(ObjectProvider.class);
        JwtDecoder decoder = jwtConfig.jwtDecoder(key, props, emptyUserRepo);

        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.issuer())
                .subject("11111111-1111-1111-1111-111111111111")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(900))
                .claim("role", "NGO")
                .build();

        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
        Jwt decoded = decoder.decode(token);

        AbstractAuthenticationToken auth = jwtConfig.jwtAuthenticationConverter().convert(decoded);
        assertThat(auth).isNotNull();
        assertThat(auth.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_NGO");
    }
}
