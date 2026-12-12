package vn.edu.hcmunre.inventory.auth;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

class JwtTokenServiceTest {
    private final Instant now = Instant.parse("2026-11-06T03:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);
    private JwtProperties properties;
    private JwtConfiguration configuration;
    private JwtEncoder encoder;
    private JwtDecoder decoder;
    private JwtTokenService service;

    @BeforeEach
    void setUp() {
        properties = new JwtProperties(Base64.getEncoder().encodeToString(new byte[32]), "inventory-test", "web-test", 900);
        configuration = new JwtConfiguration();
        var key = configuration.signingKey(properties);
        encoder = configuration.jwtEncoder(key);
        decoder = configuration.jwtDecoder(key, properties, clock);
        service = new JwtTokenService(encoder, properties, clock);
    }

    @Test
    void signsSubjectVersionAndBoundedExpiryWithoutPasswordOrRoles() {
        var user = mock(AppUser.class);
        when(user.getId()).thenReturn(7L);
        when(user.getTokenVersion()).thenReturn(3L);
        var issued = service.issueFor(user);
        var jwt = decoder.decode(issued.value());
        assertThat(jwt.getSubject()).isEqualTo("7");
        assertThat(((Number) jwt.getClaim("ver")).longValue()).isEqualTo(3L);
        assertThat(jwt.getAudience()).containsExactly("web-test");
        assertThat(issued.expiresAt()).isEqualTo(now.plusSeconds(900));
        assertThat(jwt.getClaims()).doesNotContainKeys("password", "passwordHash", "roles", "username");
    }

    @Test
    void rejectsExpiredToken() {
        var token = encode("inventory-test", "web-test", now.minusSeconds(1));
        assertThatThrownBy(() -> decoder.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsExpiredTokenUsingInjectedClock() {
        var token = encode("inventory-test", "web-test", now.plusSeconds(900));
        var later = configuration.jwtDecoder(configuration.signingKey(properties), properties,
                Clock.offset(clock, Duration.ofSeconds(901)));
        assertThatThrownBy(() -> later.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsWrongIssuerAndAudience() {
        assertThatThrownBy(() -> decoder.decode(encode("other", "web-test", now.plusSeconds(60)))).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> decoder.decode(encode("inventory-test", "other", now.plusSeconds(60)))).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsSignedTokenWithoutExpiry() {
        var claims = JwtClaimsSet.builder().issuer("inventory-test").subject("7")
                .audience(List.of("web-test")).issuedAt(now).claim("ver", 0L).build();
        assertThatThrownBy(() -> decoder.decode(sign(claims))).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTamperedSignature() {
        var parts = encode("inventory-test", "web-test", now.plusSeconds(60)).split("\\.");
        parts[2] = (parts[2].startsWith("A") ? "B" : "A") + parts[2].substring(1);
        assertThatThrownBy(() -> decoder.decode(String.join(".", parts))).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsWeakOrMalformedSigningKeyAtStartup() {
        assertThatThrownBy(() -> configuration.signingKey(new JwtProperties("invalid!", "i", "a", 900)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> configuration.signingKey(new JwtProperties("YQ==", "i", "a", 900)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private String encode(String issuer, String audience, Instant expiry) {
        return sign(JwtClaimsSet.builder().issuer(issuer).subject("7").audience(List.of(audience))
                .issuedAt(now.minusSeconds(60)).expiresAt(expiry).claim("ver", 0L).build());
    }

    private String sign(JwtClaimsSet claims) {
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
