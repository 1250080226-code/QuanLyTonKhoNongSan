package vn.edu.hcmunre.inventory.auth;

import org.springframework.security.oauth2.core.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CurrentUserAccess {
    private final UserRepository users;
    public CurrentUserAccess(UserRepository users) { this.users = users; }
    @Transactional(readOnly=true)
    public SessionUser load(long id, long tokenVersion) {
        var user = users.findWithAccessById(id).orElseThrow(CurrentUserAccess::invalid);
        if (!user.isActive() || user.getTokenVersion() != tokenVersion) throw invalid();
        return SessionUser.from(user);
    }
    public static OAuth2AuthenticationException invalid() {
        return new OAuth2AuthenticationException(new OAuth2Error("invalid_token"), "Invalid session.");
    }
}
