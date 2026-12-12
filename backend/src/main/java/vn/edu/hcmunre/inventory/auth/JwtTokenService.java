package vn.edu.hcmunre.inventory.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {
    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final Clock clock;
    public JwtTokenService(JwtEncoder encoder, JwtProperties properties, Clock clock) {
        this.encoder = encoder; this.properties = properties; this.clock = clock;
    }
    public IssuedToken issueFor(AppUser user) {
        var now = clock.instant();
        var expiry = now.plusSeconds(properties.ttlSeconds());
        var claims = JwtClaimsSet.builder().issuer(properties.issuer()).audience(List.of(properties.audience()))
                .subject(user.getId().toString()).id(UUID.randomUUID().toString())
                .issuedAt(now).expiresAt(expiry).claim("ver", user.getTokenVersion()).build();
        var token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims));
        return new IssuedToken(token.getTokenValue(), expiry);
    }
    public record IssuedToken(String value, Instant expiresAt) {}
}
