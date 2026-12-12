package vn.edu.hcmunre.inventory.auth;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

public final class CurrentUserAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    private final CurrentUserAccess access;
    public CurrentUserAuthenticationConverter(CurrentUserAccess access) { this.access = access; }
    @Override public AbstractAuthenticationToken convert(Jwt jwt) {
        long id;
        Object version = jwt.getClaim("ver");
        try {
            id = Long.parseLong(jwt.getSubject());
            if (id < 1 || !(version instanceof Long || version instanceof Integer) || ((Number) version).longValue() < 0) {
                throw CurrentUserAccess.invalid();
            }
        } catch (NumberFormatException | NullPointerException ex) { throw CurrentUserAccess.invalid(); }
        // Roles and warehouse IDs come from the current DB account, never from
        // roles supplied by the browser or an old token payload.
        var user = access.load(id, ((Number) version).longValue());
        var authorities = user.roles().stream().map(role -> new SimpleGrantedAuthority(role.name())).toList();
        return UsernamePasswordAuthenticationToken.authenticated(user, null, authorities);
    }
}
